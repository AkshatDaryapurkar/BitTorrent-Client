package com.bittorrent.peer;

import java.nio.ByteBuffer;

public class PeerMessage {

    public enum Type {
        CHOKE(0),
        UNCHOKE(1),
        INTERESTED(2),
        NOT_INTERESTED(3),
        HAVE(4),
        BITFIELD(5),
        REQUEST(6),
        PIECE(7),
        CANCEL(8),
        KEEP_ALIVE(-1);

        private final int id;

        Type(int id) {
            this.id = id;
        }
    }

    private final Type type;
    private final byte[] payload;

    public PeerMessage(Type type, byte[] payload) {
        this.type = type;
        this.payload = payload;
    }

    public Type getType() {
        return type;
    }

    public byte[] getPayload() {
        return payload;
    }

    public byte[] toBytes() {
        if (type == Type.KEEP_ALIVE) {
            return new byte[] { 0, 0, 0, 0 };
        }

        int length = 1 + (payload != null ? payload.length : 0);
        ByteBuffer buffer = ByteBuffer.allocate(4 + length);
        buffer.putInt(length);
        buffer.put((byte) type.id);
        if (payload != null) {
            buffer.put(payload);
        }
        return buffer.array();
    }

    // Static Factories for common messages
    public static PeerMessage interested() {
        return new PeerMessage(Type.INTERESTED, null);
    }

    public static PeerMessage request(int index, int begin, int length) {
        ByteBuffer buffer = ByteBuffer.allocate(12);
        buffer.putInt(index);
        buffer.putInt(begin);
        buffer.putInt(length);
        return new PeerMessage(Type.REQUEST, buffer.array());
    }

    public static PeerMessage parse(byte[] data) {
        // Assume data contains exactly one full message including length prefix
        ByteBuffer buffer = ByteBuffer.wrap(data);
        int length = buffer.getInt();

        if (length == 0) {
            return new PeerMessage(Type.KEEP_ALIVE, null);
        }

        int id = buffer.get();
        byte[] payload = new byte[length - 1]; // Length includes ID byte
        buffer.get(payload);

        Type type = getTypeById(id);
        return new PeerMessage(type, payload);
    }

    public static Type getTypeById(int id) {
        for (Type t : Type.values()) {
            if (t.id == id)
                return t;
        }
        throw new IllegalArgumentException("Unknown message ID: " + id);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(type);
        if (type == Type.REQUEST && payload != null && payload.length == 12) {
            ByteBuffer buf = ByteBuffer.wrap(payload);
            sb.append(" [index=").append(buf.getInt())
                    .append(", begin=").append(buf.getInt())
                    .append(", length=").append(buf.getInt()).append("]");
        } else if (payload != null) {
            sb.append(" [len=").append(payload.length).append("]");
        }
        return sb.toString();
    }
}
