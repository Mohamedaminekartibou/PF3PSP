package netmonitor.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Servidor principal TCP concurrent de NetMonitor. */
public final class TcpServer {

    public static final int TCP_SERVER_PORT = 5000;

    private final ClientRegistry registry;
    private final UdpBroadcaster broadcaster;
    private final ExecutorService pool;
    private final Set<Socket> activeSockets;
    private final AtomicBoolean running;
    private final AtomicBoolean shutdownRequested;

    private volatile ServerSocket serverSocket;

    public TcpServer() throws SocketException {
        registry = new ClientRegistry();
        broadcaster = new UdpBroadcaster(registry);
        // Requisito de la práctica: un pool que crea hilos según sea necesario.
        pool = Executors.newCachedThreadPool();
        activeSockets = ConcurrentHashMap.newKeySet();
        running = new AtomicBoolean(false);
        shutdownRequested = new AtomicBoolean(false);
    }

    public static void main(String[] args) {
        try {
            new TcpServer().start();
        } catch (SocketException exception) {
            System.err.println("No se pudo iniciar NetMonitor: " + exception.getMessage());
            System.err.println("Comprueba que los puertos TCP 5000 y UDP 6000 estén libres.");
        }
    }

    /** Abre el puerto TCP 5000 y delega cada cliente a un ClientHandler. */
    public void start() {
        System.out.println("Iniciando NetMonitor...");

        try (ServerSocket server = new ServerSocket(TCP_SERVER_PORT)) {
            serverSocket = server;
            running.set(true);
            System.out.println("Servidor TCP escuchando en el puerto " + TCP_SERVER_PORT);
            System.out.println("Emisor UDP activo en el puerto " + UdpBroadcaster.UDP_SERVER_PORT);
            System.out.println("Esperando clientes. Usa Ctrl+C o SHUTDOWN para detenerlo.");

            while (running.get()) {
                try {
                    Socket clientSocket = server.accept();
                    if (!running.get()) {
                        clientSocket.close();
                        break;
                    }

                    activeSockets.add(clientSocket);
                    ClientHandler handler = new ClientHandler(
                            clientSocket,
                            registry,
                            broadcaster,
                            this::shutdownServer,
                            activeSockets::remove
                    );
                    pool.execute(handler);

                } catch (SocketException exception) {
                    if (running.get()) {
                        System.err.println("Error aceptando conexiones: " + exception.getMessage());
                    }
                    break;
                }
            }

        } catch (IOException exception) {
            if (!shutdownRequested.get()) {
                System.err.println("Error del servidor TCP: " + exception.getMessage());
            }
        } finally {
            running.set(false);
            cerrarSocketsActivos();
            pool.shutdown();
            esperarFinalizacionDelPool();
            broadcaster.close();
            System.out.println("NetMonitor detenido.");
        }
    }

    /*
      Se invoca únicamente si SHUTDOWN procede de una conexión loopback.
      Primero avisa por UDP
      Después deja de aceptar conexiones y cierra las sesiones.
     */
    private void shutdownServer() {
        if (!shutdownRequested.compareAndSet(false, true)) {
            return;
        }

        System.out.println("Solicitud de apagado autorizada desde localhost.");
        broadcaster.enviarNotificacion("SERVER_DOWN|El servidor s'apaga");
        running.set(false);

        ServerSocket server = serverSocket;
        if (server != null && !server.isClosed()) {
            try {
                server.close(); // Desbloquea accept() en el hilo principal.
            } catch (IOException exception) {
                System.err.println("Error cerrando ServerSocket: " + exception.getMessage());
            }
        }

        // Desbloquea los readLine() de los ClientHandler activos.
        cerrarSocketsActivos();
    }

    private void cerrarSocketsActivos() {
        for (Socket socket : activeSockets) {
            try {
                socket.close();
            } catch (IOException exception) {
                System.err.println("Error cerrando una sesión TCP: " + exception.getMessage());
            }
        }
    }

    private void esperarFinalizacionDelPool() {
        try {
            if (!pool.awaitTermination(5, TimeUnit.SECONDS)) {
                pool.shutdownNow();
                if (!pool.awaitTermination(2, TimeUnit.SECONDS)) {
                    System.err.println("Algunos hilos no finalizaron dentro del tiempo previsto.");
                }
            }
        } catch (InterruptedException exception) {
            pool.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
