package com.bittorrent.torrent;

import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BencodeTest {

    @Test
    void testInteger() throws IOException {
        assertEquals(123L, decode("i123e"));
        assertEquals(-123L, decode("i-123e"));
        assertEquals(0L, decode("i0e"));
    }

    @Test
    void testString() throws IOException {
        assertArrayEquals("abc".getBytes(StandardCharsets.UTF_8), (byte[]) decode("3:abc"));
        assertArrayEquals("".getBytes(StandardCharsets.UTF_8), (byte[]) decode("0:"));
    }

    @Test
    void testList() throws IOException {
        List<Object> list = (List<Object>) decode("l4:spam4:eggse");
        assertEquals(2, list.size());
        assertArrayEquals("spam".getBytes(), (byte[]) list.get(0));
        assertArrayEquals("eggs".getBytes(), (byte[]) list.get(1));
    }

    @Test
    void testDictionary() throws IOException {
        Map<String, Object> map = (Map<String, Object>) decode("d3:cow3:moo4:spam4:eggse");
        assertEquals(2, map.size());
        assertArrayEquals("moo".getBytes(), (byte[]) map.get("cow"));
        assertArrayEquals("eggs".getBytes(), (byte[]) map.get("spam"));
    }

    @Test
    void testEncode() throws IOException {
        assertEquals("i123e", new String(Bencode.encode(123L)));
        assertEquals("3:abc", new String(Bencode.encode("abc")));
        
        List<Object> list = Arrays.asList(1L, "a");
        assertEquals("li1e1:ae", new String(Bencode.encode(list)));
        
        // Map order check (should be sorted by key)
        Map<String, Object> map = new HashMap<>();
        map.put("b", 2L);
        map.put("a", 1L);
        assertEquals("d1:ai1e1:bi2ee", new String(Bencode.encode(map)));
    }

    private Object decode(String s) throws IOException {
        return Bencode.decode(new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)));
    }
}
