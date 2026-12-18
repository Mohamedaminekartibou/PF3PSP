package netmonitor.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.DatagramSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/* Cliente NetMonitor: comandos por TCP y alertas asíncronas por UDP.
    Por ejemplo, cuando un cliente envía ECHO,
    recibe un OK por TCP y los clientes reciben el mensaje mediante UDP.
 */
public final class TcpClient {

    private static final String DEFAULT_HOST = "127.0.0.1";
    private static final int TCP_PORT = 5000;

    private TcpClient() {
        // Clase de aplicación: no necesita instancias.
    }

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : DEFAULT_HOST;

        try (Socket tcpSocket = new Socket(host, TCP_PORT);
             DatagramSocket udpSocket = new DatagramSocket();
             BufferedReader serverInput = new BufferedReader(
                     new InputStreamReader(tcpSocket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter serverOutput = new PrintWriter(
                     new OutputStreamWriter(tcpSocket.getOutputStream(), StandardCharsets.UTF_8), true);
             Scanner keyboard = new Scanner(System.in)) {

            // Handshake: registrar el puerto dinámico UDP antes de mostrar el menú.
            int udpPort = udpSocket.getLocalPort();
            serverOutput.println("UDPPORT " + udpPort);

            Thread udpThread = new Thread(
                    new UdpNotificationListener(udpSocket),
                    "UdpNotificationListener"
            );
            udpThread.setDaemon(true);
            udpThread.start();

            System.out.println("Conectado a NetMonitor en " + host + ":" + TCP_PORT);
            System.out.println("Puerto UDP local: " + udpPort);

            boolean connected = true;
            while (connected) {
                mostrarMenu();
                System.out.print("Selecciona una opción: ");

                if (!keyboard.hasNextLine()) {
                    break;
                }

                String option = keyboard.nextLine().trim();
                String command;

                switch (option) {
                    case "1" -> command = "TIME";
                    case "2" -> {
                        System.out.print("Texto para enviar: ");
                        String message = keyboard.hasNextLine() ? keyboard.nextLine() : "";
                        command = "ECHO " + message;
                    }
                    case "3" -> command = "COUNT";
                    case "4" -> command = "BYE";
                    case "5" -> command = "SHUTDOWN";
                    default -> {
                        System.out.println("Opción no válida. Elige un número del 1 al 5.");
                        continue;
                    }
                }

                serverOutput.println(command);
                String response = serverInput.readLine();

                if (response == null) {
                    System.out.println("El servidor ha cerrado la conexión.");
                    connected = false;
                    continue;
                }

                System.out.println("[TCP] " + response);

                if ("BYE".equals(response)
                        || response.startsWith("SHUTTING_DOWN|")) {
                    connected = false;
                }
            }

            System.out.println("Cerrando cliente TCP y UDP...");
            // Al salir del try, cerrar udpSocket desbloquea receive() en el hilo listener.

        } catch (IOException exception) {
            System.err.println("No se pudo conectar o mantener la sesión: " + exception.getMessage());
            System.err.println("Comprueba que NetMonitor esté iniciado y que TCP 5000 esté disponible.");
        }
    }

    private static void mostrarMenu() {
        System.out.println();
        System.out.println("========== NETMONITOR ==========");
        System.out.println("1. TIME      - Consultar hora del servidor");
        System.out.println("2. ECHO      - Enviar un mensaje a todos los clientes");
        System.out.println("3. COUNT     - Consultar clientes conectados");
        System.out.println("4. BYE       - Desconectar este cliente");
        System.out.println("5. SHUTDOWN  - Apagar el servidor (solo localhost)");
        System.out.println("================================");
    }
}
