package com.bittorrent.torrent;

import com.bittorrent.util.SHA1Hasher;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class TorrentParser {

    @SuppressWarnings("unchecked")
    public static TorrentMetadata parse(File file) throws IOException {
        try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
            Map<String, Object> root = (Map<String, Object>) Bencode.decode(in);
            
            String announce = new String((byte[]) root.get("announce"), StandardCharsets.UTF_8);
            
            Map<String, Object> info = (Map<String, Object>) root.get("info");
            
            // Calculate Info Hash
            byte[] infoBytes = Bencode.encode(info);
            byte[] infoHash = SHA1Hasher.hash(infoBytes);
            
            String name = new String((byte[]) info.get("name"), StandardCharsets.UTF_8);
            long pieceLength = (Long) info.get("piece length");
            byte[] pieces = (byte[]) info.get("pieces");
            
            long totalLength = 0;
            List<TorrentMetadata.FileMetadata> files = new ArrayList<>();
            
            if (info.containsKey("files")) {
                // Multi-file mode
                List<Map<String, Object>> filesList = (List<Map<String, Object>>) info.get("files");
                for (Map<String, Object> fileInfo : filesList) {
                    long length = (Long) fileInfo.get("length");
                    totalLength += length;
                    
                    List<Object> pathList = (List<Object>) fileInfo.get("path");
                    StringBuilder pathSb = new StringBuilder();
                    for (Object p : pathList) {
                        if (pathSb.length() > 0) pathSb.append("/");
                        pathSb.append(new String((byte[]) p, StandardCharsets.UTF_8));
                    }
                    files.add(new TorrentMetadata.FileMetadata(length, pathSb.toString()));
                }
            } else {
                // Single-file mode
                totalLength = (Long) info.get("length");
                files.add(new TorrentMetadata.FileMetadata(totalLength, name));
            }
            
            return new TorrentMetadata(announce, infoHash, name, pieceLength, pieces, totalLength, files);
        }
    }
}
