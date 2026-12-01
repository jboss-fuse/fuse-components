/**
 * Copyright 2013 Red Hat, Inc.
 *
 * Red Hat licenses this file to you under the Apache License, version
 * 2.0 (the "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or
 * implied.  See the License for the specific language governing
 * permissions and limitations under the License.
 *
 */
package org.fusesource.camel.component.sap.util;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * CEQ-16297: direct unit tests for {@link Util#percentEncodeNamespaceSegment(String)}
 * and {@link Util#percentDecodeNamespaceSegment(String)} -- the RFC 3986
 * percent-encode/decode pair that {@code RfcUtil}/{@code IDocUtil} apply to a
 * namespace's repository segment. These are pure, static, dependency-free
 * methods, so they are covered directly here rather than only indirectly
 * through the endpoint-level namespace tests.
 */
public class UtilTest {

    @Test
    public void testPercentEncodeNamespaceSegmentLeavesUnreservedCharactersUnescaped() {
        String unreserved = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~";

        assertThat("RFC 3986 unreserved characters must never be percent-encoded",
                Util.percentEncodeNamespaceSegment(unreserved), is(unreserved));
    }

    @Test
    public void testPercentEncodeNamespaceSegmentLeavesPcharDelimitersUnescaped() {
        // RFC 3986 pchar = unreserved / pct-encoded / sub-delims / ":" / "@" --
        // the only gen-delims legal, unescaped, within a single path segment.
        String pcharDelimiters = ":@!$&'()*+,;=";

        assertThat("characters legal in an RFC 3986 pchar must never be percent-encoded",
                Util.percentEncodeNamespaceSegment(pcharDelimiters), is(pcharDelimiters));
    }

    @Test
    public void testPercentEncodeNamespaceSegmentEscapesPathSegmentDelimiters() {
        // CEQ-16297 code review follow-up: "/", "?", "#", "[", "]" are reserved
        // at the whole-URI level, but each delimits or ends a path segment (or,
        // for "[" "]", is reserved for an IPv6 host), so RFC 3986's pchar
        // production excludes them from a single segment. Left unescaped, an
        // embedded "/" desynchronizes IDocUtil.IDocID's fixed-position parser,
        // which splits the namespace on "/".
        String delimiters = "/?#[]";
        String expected = "%2F%3F%23%5B%5D";

        assertThat(Util.percentEncodeNamespaceSegment(delimiters), is(expected));
    }

    @Test
    public void testPercentEncodeNamespaceSegmentEscapesUnsafeCharacters() {
        // Includes the exact character ("|") that SAP JCo 3.1.14 introduced into
        // live repository names and that triggered CEQ-16297.
        String unsafe = " \"<>\\^`{|}";
        String expected = "%20%22%3C%3E%5C%5E%60%7B%7C%7D";

        assertThat(Util.percentEncodeNamespaceSegment(unsafe), is(expected));
    }

    @Test
    public void testPercentEncodeNamespaceSegmentEscapesLiteralPercentSign() {
        // A literal '%' must itself be escaped, or the scheme would not be
        // unambiguously reversible.
        assertThat(Util.percentEncodeNamespaceSegment("100%"), is("100%25"));
    }

    @Test
    public void testPercentEncodeNamespaceSegmentEscapesMultiByteUtf8Characters() {
        // SAP system/destination names are not guaranteed to be ASCII-only;
        // "MUENCHEN" spelled with its umlaut is a realistic example.
        assertThat(Util.percentEncodeNamespaceSegment("MÜNCHEN"), is("M%C3%9CNCHEN"));
    }

    @Test
    public void testPercentEncodeAndDecodeAreInverses() {
        String[] samples = { "E10", "E10|0123456789", "TEST_DEST", "TEST/DEST", "100%", "MÜNCHEN", "",
                "100% E10|MÜNCHEN DEST" };

        for (String sample : samples) {
            String encoded = Util.percentEncodeNamespaceSegment(sample);
            assertThat("decode(encode(\"" + sample + "\")) must return the original value",
                    Util.percentDecodeNamespaceSegment(encoded), is(sample));
        }
    }

    @Test
    public void testPercentDecodeNamespaceSegmentHandlesARawNonAsciiCharacterWithoutCorruption() {
        // CEQ-16297 code review follow-up: the non-"%" branch used to write a
        // char straight to a ByteArrayOutputStream, which keeps only the low
        // 8 bits of an int and so silently corrupted any raw (non-percent-
        // encoded) non-ASCII character. percentEncodeNamespaceSegment always
        // escapes non-ASCII bytes, so this never occurs on this method's own
        // paired output -- but percentDecodeNamespaceSegment is a public
        // utility that could be handed a raw, un-encoded string directly.
        assertThat(Util.percentDecodeNamespaceSegment("MÜNCHEN"), is("MÜNCHEN"));
    }

    @Test
    public void testPercentDecodeNamespaceSegmentThrowsOnAMalformedEscape() {
        // Documented behavior (see the @throws tag on percentDecodeNamespaceSegment):
        // a "%" not followed by two valid hex digits is a malformed escape and
        // is deliberately not handled specially -- callers that parse a full
        // namespace URI (e.g. IDocUtil.IDocID(String)) already run this
        // through a generic try/catch.
        assertThrows(NumberFormatException.class, () -> Util.percentDecodeNamespaceSegment("%zz"));
    }

    @Test
    public void testPercentEncodeAndDecodeHandleNull() {
        assertThat(Util.percentEncodeNamespaceSegment(null), is(nullValue()));
        assertThat(Util.percentDecodeNamespaceSegment(null), is(nullValue()));
    }

}
