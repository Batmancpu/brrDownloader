package com.mangoloads.downloader;
import org.junit.Test;
import static org.junit.Assert.*;
public class SourceParserTest {
 @Test public void extractsUniqueLinks(){String page="https://epaperwala11.blogspot.com/2026/12/612.html";
 var entries=SourceParser.parse("<a href='https://devuploads.com/abc123def456'>Example paper</a><a href='https://devuploads.com/abc123def456'>duplicate</a><a href='https://bad.example/abc123def456'>Bad</a>",page);
 assertEquals(1,entries.size());assertEquals("Example paper",entries.get(0).name());}
 @Test public void rejectsLookalike(){assertFalse(SourceParser.daily("https://epaperwala11.blogspot.com.evil.example/2026/12/612.html"));assertNull(SourceParser.code("https://devuploads.com.evil.example/abc123def456"));assertFalse(SourceParser.https("http://example.org/p.pdf"));}
 @Test public void sanitizes(){assertFalse(SourceParser.safeName("../../paper").contains("/"));}
}
