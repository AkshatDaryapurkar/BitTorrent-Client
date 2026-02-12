package com.bittorrent.piece;

import java.util.BitSet;

public class Piece {
    private final int index;
    private final long length;
    private final byte[] hash;
    private final byte[] data;
    private final BitSet downloadedBlocks;
    private final int totalBlocks;
    private static final int BLOCK_SIZE = 16384;

    public Piece(int index, long length, byte[] hash) {
        this.index = index;
        this.length = length;
        this.hash = hash;
        this.data = new byte[(int) length];
        this.totalBlocks = (int) Math.ceil((double) length / BLOCK_SIZE);
        this.downloadedBlocks = new BitSet(totalBlocks);
    }

    public int getIndex() {
        return index;
    }

    public long getLength() {
        return length;
    }

    public byte[] getHash() {
        return hash;
    }

    public boolean isComplete() {
        return downloadedBlocks.cardinality() == totalBlocks;
    }

    public void addBlock(int begin, byte[] blockData) {
        int blockIndex = begin / BLOCK_SIZE;
        if (blockIndex < 0 || blockIndex >= totalBlocks) {
            throw new IllegalArgumentException("Invalid block offset: " + begin);
        }

        System.arraycopy(blockData, 0, data, begin, blockData.length);
        downloadedBlocks.set(blockIndex);
    }

    public byte[] getData() {
        return data;
    }

    public int getBlockSize() {
        return BLOCK_SIZE;
    }

    public int getTotalBlocks() {
        return totalBlocks;
    }

    public boolean hasBlock(int blockIndex) {
        return downloadedBlocks.get(blockIndex);
    }

    public boolean checkHash() {
        if (!isComplete())
            return false;
        try {
            byte[] calculatedHash = com.bittorrent.util.SHA1Hasher.hash(data);
            return java.util.Arrays.equals(hash, calculatedHash);
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}
