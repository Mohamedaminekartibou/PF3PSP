package netmonitor.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.util.function.Consumer;

/* Atiende la sesión TCP de un cliente en un hilo independiente c */
public final class ClientHandler implements Runnable {

    private static final int HANDSHAKE_TIMEOUT_MS = 15_000;

    private final Socket socket;
    private final ClientRegistry registry;
    private final UdpBroadcaster broadcaster;
    private final Runnable shutdownCallback;
    private final Consumer<Socket> onClose;

    private ClientInfo clientInfo;

    public ClientHandler(
            Socket socket,
            ClientRegistry registry,
            UdpBroadcaster broadcaster,
            Runnable shutdownCallback,
            Consumer<Socket> onClose) {
        this.socket = socket;
        this.registry = registry;
        this.broadcaster = broadcaster;
        this.shutdownCallback = shutdownCallback;
        this.onClose = onClose;
    }

    @Override
    public void run() {
        String ip = socket.getInetAddress().getHostAddress();
        String threadName = Thread.currentThread().getName();

        try (socket;
             BufferedReader input = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter output = new PrintWriter(
                     new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {

            System.out.println("[" + threadName + "] Conexión TCP desde " + ip);

            // El primer mensaje TCP debe ser UDPPORT <puerto_udp_cliente>.
            socket.setSoTimeout(HANDSHAKE_TIMEOUT_MS);
            String handshake = input.readLine();
            socket.setSoTimeout(0);

            int udpPort = obtenerPuertoUdp(handshake);
            clientInfo = new ClientInfo(socket.getInetAddress(), udpPort);
            registry.registrarClient(clientInfo);

            System.out.println("Cliente registrado: " + clientInfo
                    + " | Total: " + registry.getTotalClients());
            broadcaster.enviarNotificacion("NEW_CLIENT|" + ip + " s'ha connectat");
            enviarTotalClientes();

            String line;
            while ((line = input.readLine()) != null) {
                if (!procesarComando(line, output)) {
                    break;
                }
            }

        } catch (SocketTimeoutException exception) {
            System.out.println("El cliente " + ip + " no completó el handshake UDPPORT.");
        } catch (IOException exception) {
            if (!socket.isClosed()) {
                System.out.println("Desconexión de " + ip + ": " + exception.getMessage());
            }
        } catch (IllegalArgumentException exception) {
            System.out.println("Handshake no válido de " + ip + ": " + exception.getMessage());
        } finally {
            // La limpieza se ejecuta tanto con BYE como con cierres abruptos.
            if (clientInfo != null) {
                registry.eliminarClient(clientInfo);
                broadcaster.enviarNotificacion(
                        "CLIENT_LEFT|" + ip + " s'ha desconnectat");
                enviarTotalClientes();
                System.out.println("Cliente eliminado: " + clientInfo
                        + " | Total: " + registry.getTotalClients());
            }
            onClose.accept(socket);
        }
    }

    private int obtenerPuertoUdp(String handshake) {
        if (handshake == null) {
            throw new IllegalArgumentException("No se recibió el mensaje UDPPORT");
        }

        String[] parts = handshake.trim().split("\\s+", 2);
        if (parts.length != 2 || !"UDPPORT".equalsIgnoreCase(parts[0])) {
            throw new IllegalArgumentException("El primer mensaje debe ser UDPPORT <puerto>");
        }

        try {
            int port = Integer.parseInt(parts[1]);
            if (port < 1 || port > 65_535) {
                throw new IllegalArgumentException("Puerto UDP fuera de rango");
            }
            return port;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("El puerto UDP no es un número válido");
        }
    }

    /** Devuelve false cuando la sesión debe terminar. */
    private boolean procesarComando(String line, PrintWriter output) {
        String commandLine = line.trim();
        if (commandLine.isEmpty()) {
            output.println("ERROR|Comanda buida");
            return true;
        }

        String command;
        String argument = "";
        int separator = commandLine.indexOf(' ');
        if (separator >= 0) {
            command = commandLine.substring(0, separator).toUpperCase();
            argument = commandLine.substring(separator + 1).stripLeading();
        } else {
            command = commandLine.toUpperCase();
        }

        switch (command) {
            case "TIME" -> output.println("TIME|" + LocalTime.now().withNano(0));

            case "COUNT" -> output.println("CLIENTS|" + registry.getTotalClients());

            case "ECHO" -> {
                output.println("OK");
                String ip = socket.getInetAddress().getHostAddress();
                broadcaster.enviarNotificacion("MSG|" + ip + ": " + argument);
            }

            case "BYE" -> {
                output.println("BYE");
                return false;
            }

            case "SHUTDOWN" -> {
                if (socket.getInetAddress().isLoopbackAddress()) {
                    output.println("SHUTTING_DOWN|El servidor s'apaga");
                    shutdownCallback.run();
                    return false;
                }
                output.println("ERROR|Permís denegat");
            }

            default -> output.println("ERROR|Comanda desconeguda");
        }
        return true;
    }

    private void enviarTotalClientes() {
        int total = registry.getTotalClients();
        broadcaster.enviarNotificacion(
                "TOTAL|Actualment hi ha " + total + " clients connectats");
    }
}
