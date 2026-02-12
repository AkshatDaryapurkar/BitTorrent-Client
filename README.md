# Ultra-Fast BitTorrent Client (Lite)

A high-performance, lightweight BitTorrent client built from scratch in Java. This implementation focuses on speed, protocol accuracy, and a clean, responsive UI without the bloat of external dependencies.

---

## 🚀 One-Click Start

If you downloaded the code as a ZIP, just follow these steps:

### Windows
1.  Double-click **`run.bat`**
2.  The GUI will open directly. Click **"Open Torrent"** to select your file.
3.  Enjoy the download! (Files are saved to **`../downloads`** by default).

### macOS / Linux
1.  Open terminal and run: `chmod +x run.sh && ./run.sh`
2.  The GUI will open directly. Selection your `.torrent` file in the dialog.

---

## ✨ New Robust UI
The client now features a multi-tabbed dashboard for full visibility:

-   **Overview**: Instant view of progress, aggregate download/upload speeds, and ETA.
-   **Peers**: Real-time table showing every active connection and its health.
-   **Pieces**: A visual download grid that scales dynamically for large files.
-   **Logs**: Behind-the-scenes event logging for advanced troubleshooting.

## 🛠 Features
-   **Zero Dependencies**: Pure Java NIO. Fast startup, tiny footprint.
-   **Linear Protocol Parsing**: Highly stable message handling that prevents crashes on split packets.
-   **Rarest-First Algorithm**: Intelligent piece selection strategy for efficient swarm health.
-   **Resume Support**: Automatically saves your progress to `.state` files.

---

## 🏗 Project Structure
-   `com.bittorrent.torrent`: Metainfo and Bencode parsing.
-   `com.bittorrent.tracker`: High-speed tracker communication.
-   `com.bittorrent.peer`: Peer-wire protocol and telemetry.
-   `com.bittorrent.piece`: Selection logic and piece verification.
-   `com.bittorrent.ui`: Advanced Swing-based multi-tabbed interface.

---

## 🛡 Requirements
-   **Java 17** or higher (JDK required for on-the-fly compilation via scripts).

---

## 📝 License
This project is open-source. Feel free to use and extend!
