package pt.marazul.support;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public final class GatedTcpProxy implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(GatedTcpProxy.class);

    private final String targetHost;
    private final int targetPort;
    private final ServerSocket server;
    private final List<Socket> sockets = new CopyOnWriteArrayList<>();
    private final AtomicInteger accepted = new AtomicInteger();
    private final AtomicInteger open = new AtomicInteger();
    private volatile CountDownLatch gate = new CountDownLatch(0);
    private volatile boolean refusing;

    public GatedTcpProxy(String targetHost, int targetPort) throws IOException {
        this.targetHost = targetHost;
        this.targetPort = targetPort;
        this.server = new ServerSocket(0);
        Thread.ofVirtual().start(this::acceptLoop);
    }

    public String url() {
        return "tcp://localhost:" + server.getLocalPort();
    }

    public void hold() {
        gate = new CountDownLatch(1);
    }

    public void release() {
        gate.countDown();
    }

    public void refuse(boolean refuse) {
        refusing = refuse;
    }

    public int accepted() {
        return accepted.get();
    }

    public int open() {
        return open.get();
    }

    @Override
    public void close() throws IOException {
        release();
        server.close();
        for (Socket socket : sockets) {
            socket.close();
        }
    }

    private void acceptLoop() {
        while (!server.isClosed()) {
            try {
                Socket client = server.accept();
                sockets.add(client);
                accepted.incrementAndGet();
                if (refusing) {
                    client.close();
                } else {
                    open.incrementAndGet();
                    Thread.ofVirtual().start(() -> relay(client));
                }
            } catch (IOException e) {
                return;
            }
        }
    }

    private void relay(Socket client) {
        try (client) {
            gate.await();
            try (Socket target = new Socket(targetHost, targetPort)) {
                sockets.add(target);
                Thread upstream = Thread.ofVirtual().start(() -> pipe(client, target));
                pipe(target, client);
                upstream.join();
            }
        } catch (IOException e) {
            sockets.remove(client);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            open.decrementAndGet();
        }
    }

    private static void pipe(Socket from, Socket to) {
        try {
            from.getInputStream().transferTo(to.getOutputStream());
        } catch (IOException e) {
            closeQuietly(from);
        } finally {
            closeQuietly(to);
        }
    }

    private static void closeQuietly(Socket socket) {
        try {
            socket.close();
        } catch (IOException e) {
            log.debug("Falha ao fechar a ligação do proxy", e);
        }
    }
}
