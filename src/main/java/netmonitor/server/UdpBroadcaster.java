package netmonitor.server;

import java.net.DatagramSocket;
import java.net.SocketException;

public class UdpBroadcaster {

    public static final int UDP_SERVER_PORT = 6000;

    private final ClientRegistry registry;
    private final DatagramSocket socket;

    public UdpBroadcaster(ClientRegistry registry) throws SocketException {
        this.registry = registry;
        // El servidor mantiene un único socket UDP abierto en el puerto 6000.
        this.socket = new DatagramSocket(UDP_SERVER_PORT);
    }

}
