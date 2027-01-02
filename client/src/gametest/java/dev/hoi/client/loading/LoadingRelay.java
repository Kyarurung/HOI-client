package dev.hoi.client.loading;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

final class LoadingRelay implements AutoCloseable {
    private final ServerSocket door = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
    private final List<Socket> sockets = new CopyOnWriteArrayList<>();
    private final int target;
    private volatile boolean silent;
    LoadingRelay(int target) throws IOException {
        this.target = target;
        Thread.ofPlatform().daemon().start(this::accept);
    }
    int port() { return door.getLocalPort(); }
    void silence() { silent = true; }
    private void accept() {
        try {
            while (true) {
                var client = door.accept();
                var server = new Socket(InetAddress.getLoopbackAddress(), target);
                client.setTcpNoDelay(true);
                server.setTcpNoDelay(true);
                sockets.addAll(List.of(client, server));
                Thread.ofPlatform().daemon().start(() -> pump(client, server));
                Thread.ofPlatform().daemon().start(() -> pump(server, client));
            }
        } catch (IOException closed) { return; }
    }
    private void pump(Socket from, Socket to) {
        var buffer = new byte[1 << 16];
        try {
            for (int size; (size = from.getInputStream().read(buffer)) >= 0; ) if (!silent) to.getOutputStream().write(buffer, 0, size);
            if (!silent) to.close();
        } catch (IOException closed) { return; }
    }
    void cut() throws IOException { for (var socket : sockets) socket.close(); }
    @Override public void close() throws IOException {
        door.close();
        cut();
    }
}
