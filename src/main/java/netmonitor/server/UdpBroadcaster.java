package netmonitor.server;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Envía notificaciones UDP a todos los clientes registrados. */
public final class UdpBroadcaster implements AutoCloseable {

    public static final int UDP_SERVER_PORT = 6000;

    private final ClientRegistry registry;
    private final DatagramSocket socket;

    public UdpBroadcaster(ClientRegistry registry) throws SocketException {
        this.registry = registry;
        // El servidor mantiene un único socket UDP abierto en el puerto 6000.
        this.socket = new DatagramSocket(UDP_SERVER_PORT);
    }


    public synchronized void enviarNotificacion(String message) {
        if (socket.isClosed()) {
            return;
        }

        byte[] data = message.getBytes(StandardCharsets.UTF_8);
        List<ClientInfo> clientsCopy = registry.obtenirCopiaClients();

        for (ClientInfo client : clientsCopy) {
            try {
                DatagramPacket packet = new DatagramPacket(
                        data,
                        data.length,
                        client.getAddress(),
                        client.getUdpPort()
                );
                socket.send(packet);
            } catch (IOException exception) {
                // Un fallo al enviar a un cliente no debe impedir avisar a los demás.
                System.err.println("No se pudo enviar UDP a " + client + ": "
                        + exception.getMessage());
            }
        }
    }

    @Override
    public synchronized void close() {
        if (!socket.isClosed()) {
            socket.close();
        }
    }
}
