package com.bittorrent.io;

import com.bittorrent.piece.Piece;
import com.bittorrent.torrent.TorrentMetadata;
import com.bittorrent.torrent.TorrentMetadata.FileMetadata;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class FileManager {
    private final TorrentMetadata metadata;
    private final File downloadDir;
    private final List<FileInfo> files = new ArrayList<>();

    private static class FileInfo {
        final File file;
        final long length;
        final long startOffset;
        final long endOffset;

        FileInfo(File file, long length, long startOffset) {
            this.file = file;
            this.length = length;
            this.startOffset = startOffset;
            this.endOffset = startOffset + length;
        }
    }

    public FileManager(TorrentMetadata metadata, File downloadDir) throws IOException {
        this.metadata = metadata;
        this.downloadDir = downloadDir;
        initializeFiles();
    }

    private void initializeFiles() throws IOException {
        if (!downloadDir.exists()) {
            downloadDir.mkdirs();
        }

        long currentOffset = 0;

        if (metadata.getFiles().isEmpty()) {
            // Single file mode used filename from metadata name
            File file = new File(downloadDir, metadata.getName());
            // Create empty file if not exists
            if (!file.exists()) {
                file.createNewFile();
                try (RandomAccessFile raf = new RandomAccessFile(file, "rw")) {
                    raf.setLength(metadata.getTotalLength());
                }
            }
            files.add(new FileInfo(file, metadata.getTotalLength(), currentOffset));
        } else {
            // Multi-file mode
            for (FileMetadata tf : metadata.getFiles()) {
                File file = new File(downloadDir, String.join(File.separator, tf.getPath()));
                file.getParentFile().mkdirs();

                if (!file.exists()) {
                    file.createNewFile();
                    try (RandomAccessFile raf = new RandomAccessFile(file, "rw")) {
                        raf.setLength(tf.getLength());
                    }
                }

                files.add(new FileInfo(file, tf.getLength(), currentOffset));
                currentOffset += tf.getLength();
            }
        }
    }

    public synchronized void writePiece(Piece piece) throws IOException {
        long pieceStart = piece.getIndex() * metadata.getPieceLength();
        long pieceEnd = pieceStart + piece.getLength();

        byte[] data = piece.getData();
        int dataOffset = 0;

        for (FileInfo fileInfo : files) {
            // Check if file overlaps with piece
            if (fileInfo.endOffset > pieceStart && fileInfo.startOffset < pieceEnd) {
                long writeStartInFile = Math.max(0, pieceStart - fileInfo.startOffset);
                long writeEndInFile = Math.min(fileInfo.length, pieceEnd - fileInfo.startOffset);

                long lengthToWrite = writeEndInFile - writeStartInFile;

                // Calculate offset in piece data
                // If piece starts before file, dataOffset is relative to file start
                // If piece starts after file, dataOffset is 0

                // Detailed check:
                // Intersection start global offset: Math.max(pieceStart, fileInfo.startOffset)
                // Offset in piece: intersectionStart - pieceStart
                long globalIntersectionStart = Math.max(pieceStart, fileInfo.startOffset);
                int offsetInPiece = (int) (globalIntersectionStart - pieceStart);

                try (RandomAccessFile raf = new RandomAccessFile(fileInfo.file, "rw")) {
                    raf.seek(writeStartInFile);
                    raf.write(data, offsetInPiece, (int) lengthToWrite);
                }
            }
        }
    }
}
