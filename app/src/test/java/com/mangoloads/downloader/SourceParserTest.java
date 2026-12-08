package com.mangoloads.downloader;
import org.junit.Test;
import static org.junit.Assert.*;
public class SourceParserTest {
 @Test public void recognizesCardsInsteadOfButtons(){String html="<div><h3>The Hindu</h3><a href='https://devuploads.com/abc'>Open</a></div><div><h3>The Indian Express</h3><a href='https://example.org/ie.pdf'>Open</a></div>";
 var a=SourceParser.parse(html,"https://example.org/daily",false);assertEquals(2,a.size());assertEquals("TH",a.get(0).code());assertFalse(a.get(0).direct());assertEquals("IE",a.get(1).code());assertTrue(a.get(1).direct());}
 @Test public void rejectsUnknownAndInsecure(){assertFalse(SourceParser.https("http://example.org/a.pdf"));assertEquals(0,SourceParser.parse("<a href='https://example.org/file.pdf'>Open</a>","https://example.org",false).size());}
 @Test public void clipboard(){assertEquals("https://example.org/paper.pdf",SourceParser.firstUrl("Read https://example.org/paper.pdf."));}
}
