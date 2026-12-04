package com.oryn.terminal.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class KlyroTerminalLinksTest {
    @Test public void opensOnlyTheLinkUnderTheTap() {
        String line = "read https://first.example/page or http://localhost:3000/docs.";
        assertEquals("https://first.example/page", KlyroTerminalLinks.at(line, line.indexOf("first")));
        assertEquals("http://localhost:3000/docs", KlyroTerminalLinks.at(line, line.indexOf("3000")));
        assertNull(KlyroTerminalLinks.at(line, 0));
        assertNull(KlyroTerminalLinks.at(line, line.length() - 1));
    }

    @Test public void keepsBalancedPunctuationPortsAndEncodedPath() {
        String line = "(https://example.test/a_(b)?q=%20#fragment), <http://[::1]:8080/health>";
        assertEquals("https://example.test/a_(b)?q=%20#fragment", KlyroTerminalLinks.at(line, 11));
        assertEquals("http://[::1]:8080/health", KlyroTerminalLinks.at(line, line.indexOf("8080")));
        assertNull(KlyroTerminalLinks.at(line, line.indexOf("),")));
        assertEquals("HTTPS://example.test/caf%C3%A9", KlyroTerminalLinks.at("HTTPS://example.test/café", 1));
    }

    @Test public void rejectsCredentialsUnsafeSchemesInvalidAuthorityAndHiddenText() {
        for (String value : new String[] {
                "file:///etc/hosts", "intent://example.test", "javascript:https://example.test",
                "ssh://example.test", "nothttps://example.test", "https:///path",
                "https://alice@example.test/path", "https://example.test:70000/",
                "https://example.test/\\other", "https://example.test/" + (char) 0x202e + "evil",
                "https://[broken]/", "https://example.test/%xx"
        }) {
            for (int i = 0; i < value.length(); i++) assertNull(value, KlyroTerminalLinks.at(value, i));
        }
    }

    @Test public void aQueryDestinationIsNotAnIndependentLink() {
        String displayed = "https://first.example/?next=https://second.example/a";
        assertEquals(displayed, KlyroTerminalLinks.at(displayed, displayed.indexOf("second")));
    }

    @Test public void refusesOversizeLinksAndTruncatedLines() {
        assertNull(KlyroTerminalLinks.at("https://example.test/" + "a".repeat(2050), 0));
        assertNull(KlyroTerminalLinks.at("https://example.test/ " + "x".repeat(8192), 0));
    }
}
