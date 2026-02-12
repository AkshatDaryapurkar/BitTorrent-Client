package com.bittorrent.tracker;

import com.bittorrent.torrent.Bencode;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class TrackerResponse {
    private final int interval;
    private final List<InetSocketAddress> peers;
    private final String failureReason;

    public TrackerResponse(int interval, List<InetSocketAddress> peers) {
        this.interval = interval;
        this.peers = peers;
        this.failureReason = null;
    }

    public TrackerResponse(String failureReason) {
        this.interval = 0;
        this.peers = Collections.emptyList();
        this.failureReason = failureReason;
    }

    public int getInterval() {
        return interval;
    }

    public List<InetSocketAddress> getPeers() {
        return peers;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public boolean hasFailure() {
        return failureReason != null;
    }

    @SuppressWarnings("unchecked")
    public static TrackerResponse fromBencode(byte[] data) throws IOException {
        Map<String, Object> root = (Map<String, Object>) Bencode.decode(new ByteArrayInputStream(data));

        if (root.containsKey("failure reason")) {
             String reason = new String((byte[]) root.get("failure reason"), StandardCharsets.UTF_8);
             return new TrackerResponse(reason);
        }

        Long interval = (Long) root.get("interval");
        Object peersObj = root.get("peers");
        List<InetSocketAddress> peers = new ArrayList<>();

        if (peersObj instanceof byte[]) {
            // Compact model: 6 bytes per peer (4 IP + 2 Port)
            byte[] peersBytes = (byte[]) peersObj;
            for (int i = 0; i < peersBytes.length; i += 6) {
                if (i + 6 > peersBytes.length) break;
                
                // IP Address
                byte[] ip = new byte[4];
                System.arraycopy(peersBytes, i, ip, 0, 4);
                String ipStr = (ip[0] & 0xFF) + "." + (ip[1] & 0xFF) + "." + (ip[2] & 0xFF) + "." + (ip[3] & 0xFF);
                
                // Port (Big Endian)
                int port = ((peersBytes[i + 4] & 0xFF) << 8) | (peersBytes[i + 5] & 0xFF);
                
                peers.add(new InetSocketAddress(ipStr, port));
            }
        } else if (peersObj instanceof List) {
            // Dictionary model
            List<Map<String, Object>> peersList = (List<Map<String, Object>>) peersObj;
            for (Map<String, Object> peerMap : peersList) {
                String ip = new String((byte[]) peerMap.get("ip"), StandardCharsets.UTF_8);
                Long port = (Long) peerMap.get("port");
                peers.add(new InetSocketAddress(ip, port.intValue()));
            }
        }

        return new TrackerResponse(interval.intValue(), peers);
    }
}
