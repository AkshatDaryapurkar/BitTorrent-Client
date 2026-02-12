package com.bittorrent.torrent;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Bencode decoder for parsing BitTorrent bencoded data.
 * Supports:
 * - Integers: i<number>e
 * - Strings: <length>:<content>
 * - Lists: l<items>e
 * - Dictionaries: d<key><value>e
 */
public class Bencode {

    public static Object decode(InputStream in) throws IOException {
        int firstByte = in.read();
        if (firstByte == -1) {
            return null;
        }
        return decode(in, firstByte);
    }

    private static Object decode(InputStream in, int firstByte) throws IOException {
        char c = (char) firstByte;
        switch (c) {
            case 'i':
                return decodeInteger(in);
            case 'l':
                return decodeList(in);
            case 'd':
                return decodeDictionary(in);
            case '0': case '1': case '2': case '3': case '4':
            case '5': case '6': case '7': case '8': case '9':
                return decodeString(in, firstByte);
            default:
                throw new IllegalArgumentException("Invalid bencode prefix: " + c);
        }
    }

    private static Long decodeInteger(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int b;
        while ((b = in.read()) != 'e') {
            if (b == -1) throw new IOException("Unexpected end of stream while parsing integer");
            sb.append((char) b);
        }
        return Long.parseLong(sb.toString());
    }

    private static byte[] decodeString(InputStream in, int firstDigit) throws IOException {
        StringBuilder lengthSb = new StringBuilder();
        lengthSb.append((char) firstDigit);
        int b;
        while ((b = in.read()) != ':') {
            if (b == -1) throw new IOException("Unexpected end of stream while parsing string length");
            if (!Character.isDigit(b)) throw new IOException("Invalid character in string length: " + (char) b);
            lengthSb.append((char) b);
        }
        int length = Integer.parseInt(lengthSb.toString());
        byte[] bytes = new byte[length];
        int read = 0;
        while (read < length) {
            int count = in.read(bytes, read, length - read);
            if (count == -1) throw new IOException("Unexpected end of stream while reading string data");
            read += count;
        }
        return bytes;
    }

    public static byte[] encode(Object object) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            encode(object, out);
        } catch (IOException e) {
            throw new RuntimeException("Error encoding data", e);
        }
        return out.toByteArray();
    }

    @SuppressWarnings("unchecked")
    private static void encode(Object object, ByteArrayOutputStream out) throws IOException {
        if (object instanceof Long || object instanceof Integer) {
            encodeInteger(((Number) object).longValue(), out);
        } else if (object instanceof String) {
            encodeString(((String) object).getBytes(StandardCharsets.UTF_8), out);
        } else if (object instanceof byte[]) {
            encodeString((byte[]) object, out);
        } else if (object instanceof List) {
            encodeList((List<Object>) object, out);
        } else if (object instanceof Map) {
            encodeDictionary((Map<String, Object>) object, out);
        } else {
            throw new IllegalArgumentException("Unsupported type: " + object.getClass());
        }
    }

    private static void encodeInteger(long value, ByteArrayOutputStream out) throws IOException {
        out.write('i');
        out.write(String.valueOf(value).getBytes(StandardCharsets.UTF_8));
        out.write('e');
    }

    private static void encodeString(byte[] bytes, ByteArrayOutputStream out) throws IOException {
        out.write(String.valueOf(bytes.length).getBytes(StandardCharsets.UTF_8));
        out.write(':');
        out.write(bytes);
    }

    private static void encodeList(List<Object> list, ByteArrayOutputStream out) throws IOException {
        out.write('l');
        for (Object item : list) {
            encode(item, out);
        }
        out.write('e');
    }

    private static void encodeDictionary(Map<String, Object> map, ByteArrayOutputStream out) throws IOException {
        out.write('d');
        // Maps in Bencode must be sorted by key (byte comparison)
        // Since we use TreeMap<String, Object>, it is sorted by String natural order.
        // BitTorrent spec says "lexicographical comparison of their encoded keys".
        // String natural order is close enough for standard keys (ASCII).
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            encodeString(entry.getKey().getBytes(StandardCharsets.UTF_8), out);
            encode(entry.getValue(), out);
        }
        out.write('e');
    }

    private static List<Object> decodeList(InputStream in) throws IOException {
        List<Object> list = new ArrayList<>();
        int b;
        while ((b = in.read()) != 'e') {
            if (b == -1) throw new IOException("Unexpected end of stream while parsing list");
            list.add(decode(in, b));
        }
        return list;
    }

    private static Map<String, Object> decodeDictionary(InputStream in) throws IOException {
        Map<String, Object> map = new TreeMap<>(); // Keys must be sorted in Bencode, tracking order is good
        int b;
        while ((b = in.read()) != 'e') {
            if (b == -1) throw new IOException("Unexpected end of stream while parsing dictionary");
            
            // Key is always a string
            byte[] keyBytes;
            if (Character.isDigit(b)) {
                keyBytes = decodeString(in, b);
            } else {
                 throw new IOException("Dictionary key must be a string, found: " + (char)b);
            }
            String key = new String(keyBytes, StandardCharsets.UTF_8);
            
            // Value can be anything
            int nextByte = in.read();
            if (nextByte == -1) throw new IOException("Unexpected end of stream parsing dictionary value");
            Object value = decode(in, nextByte);
            
            map.put(key, value);
        }
        return map;
    }
}
