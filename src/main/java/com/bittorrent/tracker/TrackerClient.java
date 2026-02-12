package com.bittorrent.tracker;

import com.bittorrent.torrent.Bencode;
import com.bittorrent.torrent.TorrentMetadata;
import com.bittorrent.util.ByteUtils;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Random;

public class TrackerClient {

    private final String peerId;
    private final int port;

    public TrackerClient() {
        this.peerId = generatePeerId();
        this.port = 6881;
    }
    
    public String getPeerId() {
        return peerId;
    }
    
    private String generatePeerId() {
        StringBuilder sb = new StringBuilder("-JB1000-");
        Random random = new Random();
        for (int i = 0; i < 12; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }

    public TrackerResponse getPeers(TorrentMetadata torrent) throws IOException {
        String announceUrl = torrent.getAnnounce();
        if (announceUrl == null) {
             throw new IllegalArgumentException("Torrent does not have an announce URL");
        }
        
        // Build URL
        StringBuilder urlBuilder = new StringBuilder(announceUrl);
        urlBuilder.append(announceUrl.contains("?") ? "&" : "?");
        
        urlBuilder.append("info_hash=").append(ByteUtils.urlEncode(torrent.getInfoHash()));
        urlBuilder.append("&peer_id=").append(URLEncoder.encode(peerId, StandardCharsets.UTF_8));
        urlBuilder.append("&port=").append(port);
        urlBuilder.append("&uploaded=0");
        urlBuilder.append("&downloaded=0");
        urlBuilder.append("&left=").append(torrent.getTotalLength());
        urlBuilder.append("&compact=1"); // Request compact response
        
        System.out.println("Requesting tracker: " + urlBuilder.toString());

        HttpURLConnection connection = (HttpURLConnection) new URL(urlBuilder.toString()).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(10000);
        
        int responseCode = connection.getResponseCode();
        if (responseCode != 200) {
            throw new IOException("Tracker returned error code: " + responseCode);
        }
        
        try (InputStream in = connection.getInputStream()) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            int nRead;
            byte[] data = new byte[1024];
            while ((nRead = in.read(data, 0, data.length)) != -1) {
                buffer.write(data, 0, nRead);
            }
            buffer.flush();
            byte[] responseBytes = buffer.toByteArray();
            
            return TrackerResponse.fromBencode(responseBytes);
        }
    }
}
