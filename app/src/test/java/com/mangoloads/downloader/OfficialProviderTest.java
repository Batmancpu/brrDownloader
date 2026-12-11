package com.mangoloads.downloader;
import org.junit.Test;
import java.time.LocalDate;
import static org.junit.Assert.*;
public class OfficialProviderTest {
 private final LocalDate date=LocalDate.of(2026,12,8);
 @Test public void datedJourneyLineFullPdf(){
  String html="<title>Journey Line — Tuesday, 8 December 2026</title><h1>Journey Line — Tuesday, 8 December 2026</h1><noscript>The page reader needs JavaScript. You can <a href='/files/synthetic_123/v4/edition.pdf?download=1'>download the PDF</a> instead.</noscript>";
  OfficialProvider.Candidate c=OfficialProvider.parse("JL",date,html);
  assertNotNull(c);assertEquals("https://epaper.journeyline.in/files/synthetic_123/v4/edition.pdf?download=1",c.url());assertEquals(0,c.expectedPages());
  assertNull(OfficialProvider.parse("JL",date.minusDays(1),html));assertNull(OfficialProvider.parse("EAT",date,html));
 }
 @Test public void earlyTimesAndPublishedCount(){
  String html="<title>Early Times — Tuesday, 8 December 2026</title><p>Main edition · 12 pages</p><a href='/files/synthetic/v3/edition.pdf?download=1'>Download PDF</a>";
  assertEquals(12,OfficialProvider.parse("EAT",date,html).expectedPages());
 }
 @Test public void rejectOtherOriginsAndSinglePages(){
  assertFalse(OfficialProvider.pdfAllowed("JL","https://unrelated.example/files/id/v4/edition.pdf"));
  assertFalse(OfficialProvider.pdfAllowed("JL","https://epaper.journeyline.in/files/id/v4/page1.pdf"));
  assertFalse(OfficialProvider.pdfAllowed("JL","http://epaper.journeyline.in/files/id/v4/edition.pdf"));
  assertEquals("Journey Line",Edition.name("JL"));assertEquals("Early Times",Edition.name("EAT"));
  assertEquals("08_12_2026_JL_OFF.pdf",Edition.filename(date,"JL","OFF"));
 }
 @Test public void rejectsSubstringDate(){
  String html="<title>Journey Line — 18 December 2026</title><a href='/files/synthetic/v1/edition.pdf'>Download PDF</a>";
  assertNull(OfficialProvider.parse("JL",date,html));
  assertNotNull(OfficialProvider.parse("JL",date.plusDays(10),html));
 }
}
