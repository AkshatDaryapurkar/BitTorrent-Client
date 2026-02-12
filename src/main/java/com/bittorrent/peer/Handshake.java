package com.bittorrent.peer;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class Handshake {
    private static final String PROTOCOL_IDENTIFIER = "BitTorrent protocol";
    private static final byte[] RESERVED = new byte[8]; // 8 reserved bytes

    private final byte[] infoHash;
    private final byte[] peerId;

    public Handshake(byte[] infoHash, byte[] peerId) {
        if (infoHash.length != 20)
            throw new IllegalArgumentException("Info hash must be 20 bytes");
        if (peerId.length != 20)
            throw new IllegalArgumentException("Peer ID must be 20 bytes");
        this.infoHash = infoHash;
        this.peerId = peerId;
    }

    public byte[] getInfoHash() {
        return infoHash;
    }

    public byte[] getPeerId() {
        return peerId;
    }

    public byte[] toBytes() {
        ByteBuffer buffer = ByteBuffer.allocate(68);
        buffer.put((byte) PROTOCOL_IDENTIFIER.length());
        buffer.put(PROTOCOL_IDENTIFIER.getBytes(StandardCharsets.ISO_8859_1));
        buffer.put(RESERVED);
        buffer.put(infoHash);
        buffer.put(peerId);
        return buffer.array();
    }

    public static Handshake fromBytes(byte[] data) {
        if (data.length < 68) {
            throw new IllegalArgumentException("Invalid handshake length: " + data.length);
        }

        ByteBuffer buffer = ByteBuffer.wrap(data);
        int pstrlen = buffer.get() & 0xFF; // Unsigned byte

        if (pstrlen != 19) {
            throw new IllegalArgumentException("Invalid protocol string length: " + pstrlen);
        }

        byte[] pstrBytes = new byte[19];
        buffer.get(pstrBytes);
        String pstr = new String(pstrBytes, StandardCharsets.ISO_8859_1);

        if (!PROTOCOL_IDENTIFIER.equals(pstr)) {
            throw new IllegalArgumentException("Invalid protocol identifier: " + pstr);
        }

        byte[] reserved = new byte[8];
        buffer.get(reserved);

        byte[] infoHash = new byte[20];
        buffer.get(infoHash);

        byte[] peerId = new byte[20];
        buffer.get(peerId);

        return new Handshake(infoHash, peerId);
    }

    @Override
    public String toString() {
        return "Handshake{infoHash=..., peerId=...}";
    }
}
