package com.mangoloads.downloader;
import org.junit.Test;
import static org.junit.Assert.*;
public class NavigationPolicyTest {
 @Test public void listingRedirectsStayOnOrigin(){
  assertTrue(SourceParser.sameOrigin("https://example.org/one","https://example.org/two"));
  assertFalse(SourceParser.sameOrigin("https://example.org/one","https://example.org.evil.test/two"));
  assertFalse(SourceParser.sameOrigin("https://example.org/one","http://example.org/two"));
  assertFalse(SourceParser.sameOrigin("https://example.org/one","https://example.org:8443/two"));
 }
 @Test public void restrictedPagesAreNotPdfCandidates(){
  assertTrue(SourceParser.restrictedHost("https://devuploads.com/a"));
  assertTrue(SourceParser.restrictedHost("https://www.devuploads.com/a"));
  assertFalse(SourceParser.restrictedHost("https://devuploads.com.example.org/a"));
 }
 @org.junit.Test public void blocksAutomatedPublisherReaderWithoutBlockingUnrelatedDomains(){
  org.junit.Assert.assertTrue(SourceParser.officialHinduHost("https://epaper.thehindu.com/"));
  org.junit.Assert.assertFalse(SourceParser.officialHinduHost("https://thehindu.com.example.org/"));
  org.junit.Assert.assertFalse(SourceParser.officialHinduHost("not a URL"));
 }
}
