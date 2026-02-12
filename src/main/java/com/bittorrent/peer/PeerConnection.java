package com.bittorrent.peer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.SocketChannel;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.Queue;
import com.bittorrent.piece.PieceManager;

public class PeerConnection implements AutoCloseable {
    public enum State {
        DISCONNECTED,
        CONNECTING,
        HANDSHAKE_SENT,
        HANDSHAKE_RECEIVED,
        CONNECTED
    }

    private final InetSocketAddress address;
    private SocketChannel channel;
    private SelectionKey key;
    private State state = State.DISCONNECTED;

    // Buffers
    private final ByteBuffer readBuffer = ByteBuffer.allocate(32 * 1024); // 32KB
    private final ByteBuffer writeBuffer = ByteBuffer.allocate(32 * 1024);
    private final Queue<PeerMessage> sendQueue = new LinkedList<>();

    // Handshake details
    private byte[] expectedInfoHash;
    private byte[] selfPeerId;

    // Traffic tracking
    private long totalDownloaded = 0;
    private long totalUploaded = 0;
    private long lastDownloadCount = 0;
    private long lastUploadCount = 0;
    private double currentDownloadSpeed = 0; // bytes/sec
    private double currentUploadSpeed = 0;
    private long lastSpeedUpdateTime = System.currentTimeMillis();

    // Parsing state
    private boolean readingLength = true;
    private int currentMessageLength = -1;

    public PeerConnection(InetSocketAddress address) {
        this.address = address;
    }

    public void connect(ConnectionManager manager, byte[] infoHash, byte[] peerId) throws IOException {
        this.expectedInfoHash = infoHash;
        this.selfPeerId = peerId;

        channel = SocketChannel.open();
        channel.configureBlocking(false);
        channel.connect(address);

        state = State.CONNECTING;

        // Register with selector
        manager.register(channel, SelectionKey.OP_CONNECT, this);
    }

    public void finishConnect() throws IOException {
        if (channel.finishConnect()) {
            System.out.println("Connected to " + address);
            // Send Handshake immediately
            sendHandshake();
            state = State.HANDSHAKE_SENT;
            key.interestOps(SelectionKey.OP_READ | SelectionKey.OP_WRITE);
        }
    }

    private void sendHandshake() {
        Handshake handshake = new Handshake(expectedInfoHash, selfPeerId);
        queueBytes(handshake.toBytes());
    }

    public void read() throws IOException {
        int bytesRead = channel.read(readBuffer);
        if (bytesRead == -1) {
            close();
            return;
        }

        if (bytesRead > 0) {
            totalDownloaded += bytesRead;
            processReadBuffer();
        }
    }

    public void setPieceManager(PieceManager pieceManager) {
        this.pieceManager = pieceManager;
    }

    private PieceManager pieceManager;
    private boolean choked = true;
    private boolean amInterested = false;

    public boolean isChoked() {
        return choked;
    }

    private void processReadBuffer() throws IOException {
        readBuffer.flip();

        while (readBuffer.hasRemaining()) {
            if (state == State.HANDSHAKE_SENT || state == State.CONNECTING) {
                // Expecting Handshake (68 bytes)
                if (readBuffer.remaining() >= 68) {
                    byte[] handshakeBytes = new byte[68];
                    readBuffer.get(handshakeBytes);

                    Handshake handshake = Handshake.fromBytes(handshakeBytes);
                    if (!Arrays.equals(expectedInfoHash, handshake.getInfoHash())) {
                        System.err.println("Info hash mismatch from " + address);
                        close();
                        return;
                    }
                    System.out.println("Handshake verified with " + address);
                    state = State.CONNECTED;

                    if (pieceManager != null) {
                        pieceManager.addPeer(this);

                        // Send our bitfield if we have any pieces
                        byte[] myBitfield = pieceManager.getBitfieldBytes();
                        boolean hasPieces = false;
                        for (byte b : myBitfield)
                            if (b != 0)
                                hasPieces = true;
                        if (hasPieces) {
                            sendMessage(new PeerMessage(PeerMessage.Type.BITFIELD, myBitfield));
                        }

                        checkInterest();
                    }
                } else {
                    break;
                }
            } else if (state == State.CONNECTED) {
                // Parse Messages `<length><id><payload>`
                if (currentMessageLength == -1) {
                    if (readBuffer.remaining() >= 4) {
                        currentMessageLength = readBuffer.getInt();
                    } else {
                        break;
                    }
                }

                if (currentMessageLength == 0) {
                    handleMessage(new PeerMessage(PeerMessage.Type.KEEP_ALIVE, null));
                    currentMessageLength = -1;
                } else if (currentMessageLength > 0) {
                    if (readBuffer.remaining() >= currentMessageLength) {
                        int id = readBuffer.get() & 0xFF;
                        byte[] payload = new byte[currentMessageLength - 1];
                        readBuffer.get(payload);

                        PeerMessage msg = new PeerMessage(PeerMessage.getTypeById(id), payload);
                        handleMessage(msg);

                        currentMessageLength = -1; // Reset
                    } else {
                        break;
                    }
                }
            }
        }

        readBuffer.compact();
    }

    private void checkInterest() {
        if (pieceManager != null && !amInterested && pieceManager.isInteresting(this)) {
            System.out.println("Sending INTERESTED to " + address);
            amInterested = true;
            sendMessage(PeerMessage.interested());
        }
    }

    private void handleMessage(PeerMessage msg) {
        switch (msg.getType()) {
            case CHOKE:
                choked = true;
                break;
            case UNCHOKE:
                choked = false;
                requestMoreBlocks();
                break;
            case HAVE:
                if (pieceManager != null && msg.getPayload().length == 4) {
                    int index = ByteBuffer.wrap(msg.getPayload()).getInt();
                    pieceManager.handleHave(this, index);
                    checkInterest();
                    if (!choked)
                        requestMoreBlocks(); // Might be interesting now
                }
                break;
            case BITFIELD:
                if (pieceManager != null) {
                    pieceManager.handleBitfield(this, msg.getPayload());
                    checkInterest();
                    if (!choked)
                        requestMoreBlocks();
                }
                break;
            case PIECE:
                // payload: index(4) + begin(4) + block(N)
                if (pieceManager != null && msg.getPayload().length > 8) {
                    ByteBuffer buf = ByteBuffer.wrap(msg.getPayload());
                    int index = buf.getInt();
                    int begin = buf.getInt();
                    byte[] block = new byte[msg.getPayload().length - 8];
                    buf.get(block);

                    pieceManager.handlePiece(this, index, begin, block);
                    requestMoreBlocks(); // Pipeline next
                }
                break;
            default:
                break;
        }
    }

    private void requestMoreBlocks() {
        if (pieceManager == null || choked)
            return;

        PeerMessage request = pieceManager.getNextRequest(this);
        if (request != null) {
            System.out.println("Requesting " + request + " from " + address);
            sendMessage(request);
        }
    }

    public void write() throws IOException {
        synchronized (sendQueue) {
            // Fill write buffer from queue
            while (writeBuffer.hasRemaining() && !sendQueue.isEmpty()) {
                PeerMessage msg = sendQueue.peek();
                byte[] bytes = msg.toBytes();
                if (writeBuffer.remaining() >= bytes.length) {
                    writeBuffer.put(bytes);
                    sendQueue.poll();
                } else {
                    break; // Buffer full
                }
            }
        }

        writeBuffer.flip();
        if (writeBuffer.hasRemaining()) {
            int bytesWritten = channel.write(writeBuffer);
            if (bytesWritten > 0) {
                totalUploaded += bytesWritten;
            }
        }
        writeBuffer.compact();

        // If queue empty and buffer empty, stop writing
        if (sendQueue.isEmpty() && writeBuffer.position() == 0) {
            key.interestOps(SelectionKey.OP_READ);
        }
    }

    public void sendMessage(PeerMessage message) {
        synchronized (sendQueue) {
            sendQueue.add(message);
        }
        if (key != null && key.isValid()) {
            key.interestOps(key.interestOps() | SelectionKey.OP_WRITE);
        }
    }

    private void queueBytes(byte[] bytes) {
        // Direct write for handshake or manual bytes
        writeBuffer.put(bytes);
        // Ensure we try to write
        if (key != null && key.isValid()) {
            key.interestOps(key.interestOps() | SelectionKey.OP_WRITE);
        }
    }

    public void setKey(SelectionKey key) {
        this.key = key;
    }

    public InetSocketAddress getAddress() {
        return address;
    }

    @Override
    public void close() throws IOException {
        state = State.DISCONNECTED;
        if (channel != null) {
            channel.close();
        }
        if (key != null) {
            key.cancel();
        }
    }

    // Statistcs methods
    public long getTotalDownloaded() {
        return totalDownloaded;
    }

    public long getTotalUploaded() {
        return totalUploaded;
    }

    public void updateSpeeds() {
        long now = System.currentTimeMillis();
        long durationMs = now - lastSpeedUpdateTime;
        if (durationMs > 0) {
            currentDownloadSpeed = (totalDownloaded - lastDownloadCount) * 1000.0 / durationMs;
            currentUploadSpeed = (totalUploaded - lastUploadCount) * 1000.0 / durationMs;

            lastDownloadCount = totalDownloaded;
            lastUploadCount = totalUploaded;
            lastSpeedUpdateTime = now;
        }
    }

    public double getDownloadSpeed() {
        return currentDownloadSpeed;
    }

    public double getUploadSpeed() {
        return currentUploadSpeed;
    }

    public State getState() {
        return state;
    }
}
