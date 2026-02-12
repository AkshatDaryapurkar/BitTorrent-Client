package com.bittorrent.peer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.SocketChannel;
import java.nio.channels.spi.SelectorProvider;
import java.util.Iterator;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import com.bittorrent.torrent.TorrentMetadata;

public class ConnectionManager implements Runnable {
    private Selector selector;
    private final ConcurrentHashMap<String, PeerConnection> connections = new ConcurrentHashMap<>();
    private volatile boolean running = false;

    // Context
    private byte[] infoHash;
    private byte[] peerId;
    private com.bittorrent.piece.PieceManager pieceManager;

    public ConnectionManager(byte[] infoHash, byte[] peerId, TorrentMetadata metadata) throws IOException {
        this.selector = SelectorProvider.provider().openSelector();
        this.infoHash = infoHash;
        this.peerId = peerId;
        if (metadata != null) {
            this.pieceManager = new com.bittorrent.piece.PieceManager(metadata);
        }
    }

    public ConnectionManager(byte[] infoHash, byte[] peerId) throws IOException {
        this(infoHash, peerId, null);
    }

    public void setFileManager(com.bittorrent.io.FileManager fileManager) {
        if (pieceManager != null) {
            pieceManager.setFileManager(fileManager);
        }
    }

    public void restoreState(java.util.BitSet state) {
        if (pieceManager != null) {
            pieceManager.restoreState(state);
        }
    }

    public com.bittorrent.piece.PieceManager getPieceManager() {
        return pieceManager;
    }

    public java.util.BitSet getCompletedPieces() {
        return pieceManager != null ? pieceManager.getCompletedPieces() : null;
    }

    public int getActiveConnectionCount() {
        return connections.size();
    }

    public java.util.Collection<PeerConnection> getConnections() {
        return connections.values();
    }

    public double getDownloadSpeed() {
        double total = 0;
        for (PeerConnection pc : connections.values()) {
            total += pc.getDownloadSpeed();
        }
        return total;
    }

    public double getUploadSpeed() {
        double total = 0;
        for (PeerConnection pc : connections.values()) {
            total += pc.getUploadSpeed();
        }
        return total;
    }

    public void updateAllSpeeds() {
        for (PeerConnection pc : connections.values()) {
            pc.updateSpeeds();
        }
    }

    public void start() {
        running = true;
        new Thread(this, "NIO-Selector-Thread").start();
    }

    public void stop() {
        running = false;
        if (selector != null) {
            try {
                selector.wakeup();
                selector.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public void addPeer(InetSocketAddress address) {
        String key = address.getHostString() + ":" + address.getPort();
        if (connections.containsKey(key))
            return;

        try {
            System.out.println("Adding peer: " + address);
            PeerConnection peer = new PeerConnection(address);
            if (pieceManager != null) {
                peer.setPieceManager(pieceManager);
            }
            connections.put(key, peer);

            // Initiate connection
            // We need to wake up selector to register, or do it in the selector thread
            // For simplicity, we'll assume PeerConnection.connect calls register which
            // might block if selector is waiting
            // Better: invokeLater mechanism.

            peer.connect(this, infoHash, peerId);

        } catch (IOException e) {
            System.err.println("Failed to connect to " + address + ": " + e.getMessage());
        }
    }

    public void register(SocketChannel channel, int ops, PeerConnection att) throws IOException {
        // Wake up selector to allow registration if it's blocked on select()
        selector.wakeup();
        channel.register(selector, ops, att);
    }

    @Override
    public void run() {
        System.out.println("ConnectionManager started.");
        while (running) {
            try {
                if (selector.select(1000) == 0)
                    continue;

                Set<SelectionKey> selectedKeys = selector.selectedKeys();
                Iterator<SelectionKey> iterator = selectedKeys.iterator();

                while (iterator.hasNext()) {
                    SelectionKey key = iterator.next();
                    iterator.remove();

                    if (!key.isValid())
                        continue;

                    PeerConnection peer = (PeerConnection) key.attachment();
                    peer.setKey(key); // Ensure peer has latest key reference

                    try {
                        if (key.isValid() && key.isConnectable()) {
                            peer.finishConnect();
                        }
                        if (key.isValid() && key.isReadable()) {
                            // System.out.println("Readable: " + peer.getAddress());
                            peer.read();
                        }
                        if (key.isValid() && key.isWritable()) {
                            peer.write();
                        }
                    } catch (IOException e) {
                        System.err.println("IO Error for " + peer.getAddress() + ": " + e.getMessage());
                        peer.close();
                        key.cancel();
                    }
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}
