package com.bittorrent.torrent;

import com.bittorrent.util.ByteUtils;
import java.util.List;

public class TorrentMetadata {
    private final String announce;
    private final byte[] infoHash;
    private final String name;
    private final long pieceLength;
    private final byte[] pieces;
    private final long totalLength;
    private final List<FileMetadata> files;

    public TorrentMetadata(String announce, byte[] infoHash, String name, long pieceLength, byte[] pieces, long totalLength, List<FileMetadata> files) {
        this.announce = announce;
        this.infoHash = infoHash;
        this.name = name;
        this.pieceLength = pieceLength;
        this.pieces = pieces;
        this.totalLength = totalLength;
        this.files = files;
    }

    public String getAnnounce() {
        return announce;
    }

    public byte[] getInfoHash() {
        return infoHash;
    }

    public String getHexInfoHash() {
        return ByteUtils.bytesToHex(infoHash);
    }

    public String getName() {
        return name;
    }

    public long getPieceLength() {
        return pieceLength;
    }

    public byte[] getPieces() {
        return pieces;
    }

    public long getTotalLength() {
        return totalLength;
    }

    public List<FileMetadata> getFiles() {
        return files;
    }

    public boolean isMultiFile() {
        return files != null && !files.isEmpty();
    }

    public static class FileMetadata {
        private final long length;
        private final String path;

        public FileMetadata(long length, String path) {
            this.length = length;
            this.path = path;
        }

        public long getLength() {
            return length;
        }

        public String getPath() {
            return path;
        }
    }
    
    @Override
    public String toString() {
        return "TorrentMetadata{" +
                "name='" + name + '\'' +
                ", infoHash=" + getHexInfoHash() +
                ", pieceLength=" + pieceLength +
                ", totalLength=" + totalLength +
                ", isMultiFile=" + isMultiFile() +
                '}';
    }
}
