package com.mangoloads.downloader;
import org.junit.Test;
import java.time.LocalDate;
import static org.junit.Assert.*;
public class EditionTest {
 @Test public void dateAndFilename(){LocalDate d=LocalDate.of(2026,12,8);assertEquals(d,Edition.fromText("Newspapers 8/12",d));assertEquals(d,Edition.fromText("Tuesday, 8 December 2026",d));assertEquals("08_12_2026_TH_EPW.pdf",Edition.filename(d,"TH","EPW"));assertEquals("08122026_TH_EPW.pdf",Edition.legacyFilename(d,"TH","EPW"));}
 @Test public void recognizesNames(){assertEquals("TH",Edition.identify("The Hindu Open"));assertEquals("IE",Edition.identify("Indian Express"));assertNull(Edition.identify("Open"));assertNull(Edition.identify("The Hindu Indian Express"));}
 @Test public void retries(){assertTrue(Edition.retryable(429));assertFalse(Edition.retryable(403));}
}
