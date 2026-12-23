package dev.quant.os;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Collections;

public class AdBlockTest {

    @Test
    public void blocksExactHost() {
        assertTrue(AdBlock.blocked("doubleclick.net"));
    }

    @Test
    public void blocksSubdomain() {
        assertTrue(AdBlock.blocked("ads.doubleclick.net"));
    }

    @Test
    public void ignoresCase() {
        assertTrue(AdBlock.blocked("ADS.DoubleClick.NET"));
    }

    @Test
    public void allowsNearMiss() {
        assertFalse(AdBlock.blocked("notdoubleclick.net"));
        assertFalse(AdBlock.blocked("doubleclick.net.evil.com"));
    }

    @Test
    public void allowsNullAndEmpty() {
        assertFalse(AdBlock.blocked(null));
        assertFalse(AdBlock.blocked(""));
    }

    /* ---------------- rules ---------------- */

    private static Filters list(String... rules) throws Exception {
        return Filters.of(new StringReader(String.join("\n", rules)));
    }

    private static void use(String... rules) throws Exception {
        AdBlock.use(list(rules), null, Collections.<String>emptySet(), "standard");
    }

    private static boolean blocks(String url, int type) {
        return AdBlock.blocks(url, type, "news.site.com");
    }

    @After
    public void reset() throws Exception {
        use("! nothing");
        AdBlock.onPage(null);
    }

    @Test
    public void anchorsAndWildcards() throws Exception {
        use("||ads.net^", "/banner/*/img^", "|https://start.com/x", "end.gif|", "||cdn.com^*/promo.", "-adframe.");
        assertTrue(blocks("https://a.ads.net/x.js", Filters.SCRIPT));
        assertFalse(blocks("https://bads.net/x.js", Filters.SCRIPT));
        assertTrue(blocks("https://ads.net./x.js", Filters.SCRIPT));
        assertFalse(blocks("https://ads.net.org/x.js", Filters.SCRIPT));
        assertTrue(blocks("https://x.com/banner/foo/img", Filters.IMAGE));
        assertTrue(blocks("https://x.com/banner/foo/bar/img?x", Filters.IMAGE));
        assertFalse(blocks("https://x.com/banner/img", Filters.IMAGE));
        assertFalse(blocks("https://x.com/banner/foo/imgraph", Filters.IMAGE));
        assertTrue(blocks("https://start.com/xyz", Filters.XHR));
        assertFalse(blocks("https://y.com/?u=https://start.com/x", Filters.XHR));
        assertTrue(blocks("https://x.com/the_end.gif", Filters.IMAGE));
        assertFalse(blocks("https://x.com/end.gif?1", Filters.IMAGE));
        assertTrue(blocks("https://eu.cdn.com/a/promo.js", Filters.SCRIPT));
        assertFalse(blocks("https://other.com/cdn.com/a/promo.js", Filters.SCRIPT));
        assertTrue(blocks("https://x.com/a-adframe.html", Filters.FRAME));
    }

    @Test
    public void typesPartiesAndPages() throws Exception {
        use("||t.com^$script", "||p.com^$third-party", "/own.js$~third-party", "||d.com^$domain=site.com|~news.site.com",
                "||e.com^$domain=site.com", "||n.com^$~image", "||pop.com^$popup", "$frame,domain=other.com");
        assertTrue(blocks("https://t.com/a", Filters.SCRIPT));
        assertFalse(blocks("https://t.com/a", Filters.IMAGE));
        assertTrue(blocks("https://t.com/a", Filters.UNKNOWN));
        assertTrue(blocks("https://p.com/a", Filters.IMAGE));
        assertFalse(AdBlock.blocks("https://p.com/a", Filters.IMAGE, "www.p.com"));
        assertFalse(blocks("https://x.com/own.js", Filters.SCRIPT));
        assertTrue(blocks("https://cdn.site.com/own.js", Filters.SCRIPT));
        assertFalse(blocks("https://d.com/", Filters.SCRIPT));
        assertTrue(AdBlock.blocks("https://d.com/", Filters.SCRIPT, "www.site.com"));
        assertTrue(blocks("https://e.com/", Filters.SCRIPT));
        assertFalse(AdBlock.blocks("https://e.com/", Filters.SCRIPT, "mysite.com"));
        assertFalse(blocks("https://n.com/", Filters.IMAGE));
        assertTrue(blocks("https://n.com/", Filters.STYLE));
        assertFalse(blocks("https://pop.com/a.js", Filters.SCRIPT));
        assertTrue(AdBlock.blocks("https://z.com/", Filters.FRAME, "other.com"));
    }

    @Test
    public void exceptionsAndImportant() throws Exception {
        use("||a.com^", "||b.com^$important", "@@||a.com/ok.js", "@@||b.com^", "@@||free.org^$document");
        assertTrue(blocks("https://a.com/x.js", Filters.SCRIPT));
        assertFalse(blocks("https://a.com/ok.js", Filters.SCRIPT));
        assertTrue(blocks("https://b.com/x.js", Filters.SCRIPT));
        assertFalse(AdBlock.blocks("https://a.com/x.js", Filters.SCRIPT, "www.free.org"));
    }

    @Test
    public void unsupportedRulesAreSkipped() throws Exception {
        assertEquals(0, list("/ad[0-9]+/", "||x.com^$redirect=noop.js", "||x.com^$csp=script-src", "a.com#?#div:-abp-has(p)",
                "a.com##+js(x)", "a.com##div:has-text(Ad)", "*", "! comment", "[Adblock Plus]", "").size);
    }

    @Test
    public void shieldsPanelDecides() throws Exception {
        Filters full = list("||a.com^", "##.ad");
        AdBlock.use(full, null, Collections.singleton("site.com"), "standard");
        assertFalse(blocks("https://a.com/x.js", Filters.SCRIPT));
        assertEquals("", AdBlock.css("news.site.com"));
        assertTrue(AdBlock.blocks("https://a.com/x.js", Filters.SCRIPT, "else.com"));
        AdBlock.use(full, null, Collections.<String>emptySet(), "off");
        assertFalse(blocks("https://a.com/x.js", Filters.SCRIPT));
        AdBlock.use(full, list("@@||a.com^", "||mine.com^", "@@||trusted.com^$document", "trusted.com#@#*"), Collections.<String>emptySet(), "standard");
        assertFalse(blocks("https://a.com/x.js", Filters.SCRIPT));
        assertTrue(blocks("https://mine.com/x.js", Filters.SCRIPT));
        assertFalse(AdBlock.blocks("https://mine.com/x.js", Filters.SCRIPT, "trusted.com"));
        assertEquals("", AdBlock.css("trusted.com"));
        assertFalse(blocks("https://video.com/embed", Filters.FRAME));
        AdBlock.use(full, null, Collections.<String>emptySet(), "aggressive");
        assertTrue(blocks("https://video.com/embed", Filters.FRAME));
        assertFalse(blocks("https://cdn.site.com/embed", Filters.FRAME));
        assertFalse(blocks("https://video.com/a.js", Filters.SCRIPT));
    }

    @Test
    public void hidesAdBoxes() throws Exception {
        use("##.ad", "##.gen", "site.com##.own", "site.com,~news.site.com##.notnews", "news.site.com#@#.gen",
                "google.*##.g", "@@||plain.com^$generichide", "plain.com##.p", "@@||bare.com^$elemhide", "~x.com##.most", "##a{color:red}");
        String css = AdBlock.css("news.site.com");
        assertTrue(css.contains(".ad") && css.contains(".own") && css.contains(".most"));
        assertFalse(css.contains(".gen") || css.contains(".notnews") || css.contains(".g{") || css.contains("red"));
        assertTrue(AdBlock.css("www.site.com").contains(".notnews"));
        assertTrue(AdBlock.css("www.google.de").contains(".g{"));
        assertFalse(AdBlock.css("x.com").contains(".most"));
        assertEquals(".p{display:none!important}\n", AdBlock.css("plain.com"));
        assertEquals("", AdBlock.css("bare.com"));
    }

    @Test
    public void popUnders() throws Exception {
        use("||advert.net^$third-party", "||trap.net^$document");
        assertTrue(AdBlock.blocksJump("https://advert.net/x", false));
        assertFalse(AdBlock.blocksJump("https://advert.net/x", true));
        assertTrue(AdBlock.blocksJump("https://trap.net/x", true));
        assertTrue(AdBlock.blocksJump("https://doubleclick.net/x", true));
        assertFalse(AdBlock.blocksJump("https://wikipedia.org/", false));
    }

    @Test
    public void siteOwners() {
        assertEquals("b.co.uk", Filters.root("a.b.co.uk"));
        assertEquals("b.com", Filters.root("a.b.com"));
        assertEquals("t.co", Filters.root("t.co"));
        assertEquals("10.0.0.1", Filters.root("10.0.0.1"));
        assertEquals("localhost", Filters.root("localhost"));
    }

    @Test
    public void realLists() throws Exception {
        String text = new String(Files.readAllBytes(Paths.get("src/main/assets/blocklist.txt")), StandardCharsets.UTF_8);
        Filters f = Filters.of(new StringReader(text));
        assertTrue("rules: " + f.size, f.size > 100000);
        AdBlock.use(f, null, Collections.<String>emptySet(), "standard");
        assertTrue(blocks("https://securepubads.g.doubleclick.net/tag/js/gpt.js", Filters.SCRIPT));
        assertTrue(blocks("https://www.google-analytics.com/analytics.js", Filters.SCRIPT));
        assertTrue(blocks("https://static.criteo.net/js/ld/publishertag.js", Filters.UNKNOWN));
        assertFalse(blocks("https://news.site.com/css/main.css", Filters.STYLE));
        assertFalse(blocks("https://upload.wikimedia.org/wikipedia/commons/a/a9/Example.jpg", Filters.IMAGE));
        assertFalse(blocks("https://code.jquery.com/jquery-3.7.1.min.js", Filters.SCRIPT));
        assertFalse(blocks("https://www.youtube.com/embed/abc", Filters.FRAME));
        assertTrue(AdBlock.css("example.com").length() > 100000);
    }
}
