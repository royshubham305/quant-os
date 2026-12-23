package dev.quant.os;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SiteDataTest {
    @Test
    public void burnNeverTouchesTheOsPagesOwnSite() {
        assertFalse(SiteData.wipeable("appassets.androidplatform.net"));
        assertFalse(SiteData.wipeable("androidplatform.net"));
        assertFalse(SiteData.wipeable("other.androidplatform.net"));
    }

    @Test
    public void ordinarySitesAreWipeable() {
        assertTrue(SiteData.wipeable("example.org"));
        assertTrue(SiteData.wipeable("notandroidplatform.net"));
        assertFalse(SiteData.wipeable(null));
        assertFalse(SiteData.wipeable(""));
    }
}
