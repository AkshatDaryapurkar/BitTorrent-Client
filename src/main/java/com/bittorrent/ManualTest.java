package com.bittorrent;

import com.bittorrent.torrent.Bencode;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ManualTest {
    public static void main(String[] args) {
        try {
            testInteger();
            testString();
            testList();
            testDictionary();
            testEncode();
            System.out.println("ALL TESTS PASSED");
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }

    static void assertEquals(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new RuntimeException("Assertion failed: expected " + expected + ", got " + actual);
        }
    }

    static void assertArrayEquals(byte[] expected, byte[] actual) {
        if (!Arrays.equals(expected, actual)) {
            throw new RuntimeException("Assertion failed: array mismatch");
        }
    }

    static void testInteger() throws IOException {
        System.out.println("Testing Integer...");
        assertEquals(123L, decode("i123e"));
        assertEquals(-123L, decode("i-123e"));
        assertEquals(0L, decode("i0e"));
    }

    static void testString() throws IOException {
        System.out.println("Testing String...");
        assertArrayEquals("abc".getBytes(StandardCharsets.UTF_8), (byte[]) decode("3:abc"));
        assertArrayEquals("".getBytes(StandardCharsets.UTF_8), (byte[]) decode("0:"));
    }

    static void testList() throws IOException {
        System.out.println("Testing List...");
        List<Object> list = (List<Object>) decode("l4:spam4:eggse");
        assertEquals(2, list.size());
        assertArrayEquals("spam".getBytes(), (byte[]) list.get(0));
        assertArrayEquals("eggs".getBytes(), (byte[]) list.get(1));
    }

    static void testDictionary() throws IOException {
        System.out.println("Testing Dictionary...");
        Map<String, Object> map = (Map<String, Object>) decode("d3:cow3:moo4:spam4:eggse");
        assertEquals(2, map.size());
        assertArrayEquals("moo".getBytes(), (byte[]) map.get("cow"));
        assertArrayEquals("eggs".getBytes(), (byte[]) map.get("spam"));
    }

    static void testEncode() throws IOException {
        System.out.println("Testing Encode...");
        assertEquals("i123e", new String(Bencode.encode(123L)));
        assertEquals("3:abc", new String(Bencode.encode("abc")));
        
        List<Object> list = Arrays.asList(1L, "a");
        assertEquals("li1e1:ae", new String(Bencode.encode(list)));
        
        Map<String, Object> map = new HashMap<>();
        map.put("b", 2L);
        map.put("a", 1L);
        assertEquals("d1:ai1e1:bi2ee", new String(Bencode.encode(map)));
    }

    private static Object decode(String s) throws IOException {
        return Bencode.decode(new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)));
    }
}
