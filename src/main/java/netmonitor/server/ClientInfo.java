package netmonitor.server;

import java.net.InetAddress;
import java.util.Objects;


 // Información UDP necesaria para enviar notificaciones a un cliente.

public final class ClientInfo {

    private final InetAddress address;
    private final int udpPort;

    public ClientInfo(InetAddress address, int udpPort) {
        this.address = Objects.requireNonNull(address, "La dirección IP no puede ser null");
        if (udpPort < 1 || udpPort > 65_535) {
            throw new IllegalArgumentException("El puerto UDP debe estar entre 1 y 65535");
        }
        this.udpPort = udpPort;
    }

    public InetAddress getAddress() {
        return address;
    }

    public int getUdpPort() {
        return udpPort;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof ClientInfo other)) {
            return false;
        }
        return udpPort == other.udpPort && address.equals(other.address);
    }

    @Override
    public int hashCode() {
        return Objects.hash(address, udpPort);
    }

    @Override
    public String toString() {
        return address.getHostAddress() + ":" + udpPort;
    }
}
