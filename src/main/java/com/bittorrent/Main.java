package com.bittorrent;

import com.bittorrent.client.Client;
import java.io.File;

public class Main {
    public static void main(String[] args) {
        Client client = new Client();

        String torrentPath = null;
        boolean gui = true;
        File downloadDir = new File("../downloads");

        if (args.length > 0) {
            torrentPath = args[0];
        }

        if (args.length > 1 && args[1].equalsIgnoreCase("--cli")) {
            gui = false;
        }

        try {
            client.start(torrentPath, downloadDir, gui);
        } catch (Exception e) {
            System.err.println("Fatal Error during startup:");
            e.printStackTrace();
        }
    }
}
