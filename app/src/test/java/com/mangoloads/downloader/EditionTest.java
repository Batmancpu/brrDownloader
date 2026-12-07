package com.mangoloads.downloader;
import org.junit.Test;
import static org.junit.Assert.*;
public class EditionTest {
 @Test public void parsesDate(){assertEquals("2026-12-06",Edition.from("https://epaperwala11.blogspot.com/2026/12/612.html","6/12"));assertEquals("2026-12-06",Edition.from("https://epaperwala11.blogspot.com/2026/12/612.html",""));assertEquals("2026-12-07",Edition.from("https://epaperwala11.blogspot.com/2026/12/712.html","7/12"));}
 @Test public void rejectsInvalid(){assertEquals("",Edition.from("https://epaperwala11.blogspot.com/2026/02/3102.html","31/2"));}
 @Test public void identity(){String a="https://devuploads.com/abc123def456";assertEquals(Edition.id("2026-12-06",a),Edition.id("2026-12-06",a+"/paper.pdf"));assertNotEquals(Edition.id("2026-12-06",a),Edition.id("2026-12-07",a));}
 @Test public void retries(){assertTrue(Edition.retryable(429));assertTrue(Edition.retryable(503));assertFalse(Edition.retryable(403));assertFalse(Edition.retryable(404));}
 @Test public void filename(){assertFalse(Edition.filename("../paper","2026-12-06",Edition.id("2026-12-06","https://example.org/p.pdf")).contains("/"));}
}
