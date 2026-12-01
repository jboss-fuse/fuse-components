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
package org.fusesource.camel.component.sap;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.URISyntaxException;

import org.apache.camel.builder.RouteBuilder;
import org.fusesource.camel.component.sap.model.idoc.Document;
import org.fusesource.camel.component.sap.model.idoc.IdocPackage;
import org.fusesource.camel.component.sap.model.idoc.Segment;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import com.sap.conn.idoc.jco.JCoIDoc;
import com.sap.conn.jco.JCoDestinationManager;

/**
 * CEQ-16297: IDoc-side counterpart of
 * {@link SapSynchronousRfcDestinationConfiguredNamespaceEncodingTest}. With
 * {@code useDestinationNameForNamespace=true}, the namespace key is the
 * configured destination name -- and if that name itself contains a
 * character illegal in a URI, it must still come out percent-encoded.
 *
 * @see SapTransactionalIDocDestinationConfiguredNamespaceTest
 * @see SapTransactionalIDocDestinationNamespaceEncodingTest
 */
public class SapTransactionalIDocDestinationConfiguredNamespaceEncodingTest extends SapIDocTestSupport {

    private static final String UNSAFE_DESTINATION_NAME = TEST_DEST + "|01";

    private MockedStatic<JCoDestinationManager> dest;
    private MockedStatic<JCoIDoc> idoc;

    @Override
    public void setupResources() throws Exception {
        super.setupResources();

        this.dest = Mockito.mockStatic(JCoDestinationManager.class);
        this.dest.when(() -> JCoDestinationManager.getDestination(TEST_DEST)).thenReturn(mockDestination);
        this.dest.when(() -> JCoDestinationManager.getDestination(UNSAFE_DESTINATION_NAME)).thenReturn(mockDestination);
        this.idoc = Mockito.mockStatic(JCoIDoc.class);
        this.idoc.when(() -> JCoIDoc.getIDocRepository(mockDestination)).thenReturn(mockIDocRepository);
    }

    @Test
    public void testConfiguredNamespaceIsEncodedWhenTheDestinationNameItselfIsUnsafe() throws Exception {

        // Given: a live repository name that must be ignored once opted in, and an
        // endpoint whose configured destination name itself needs percent-encoding
        when(mockIDocRepository.getName()).thenReturn("E10");

        SapTransactionalIDocDestinationEndpoint endpoint = context.getEndpoint(
                "sap-idoc-destination:" + TEST_DEST + ":" + TEST_IDOC_TYPE + ":" + TEST_IDOC_TYPE_EXTENSION + ":"
                        + TEST_SYSTEM_RELEASE + ":" + TEST_APPLICATION_RELEASE + "?useDestinationNameForNamespace=true",
                SapTransactionalIDocDestinationEndpoint.class);
        endpoint.setDestinationName(UNSAFE_DESTINATION_NAME);

        // When
        Document document = endpoint.createDocument();
        Segment rootSegment = document.getRootSegment();
        String actualNamespace = rootSegment.eClass().getEPackage().getNsURI();

        // Then
        String expectedNamespace = IdocPackage.eNS_URI + "/TEST_DEST%7C01/" + TEST_IDOC_TYPE + "/"
                + TEST_IDOC_TYPE_EXTENSION + "/" + TEST_SYSTEM_RELEASE + "/" + TEST_APPLICATION_RELEASE;
        assertThat("the configured destination name must be percent-encoded in the namespace, "
                + "just like a live JCo-reported identity would be",
                actualNamespace, is(expectedNamespace));

        boolean isValidUri;
        try {
            new URI(actualNamespace);
            isValidUri = true;
        } catch (URISyntaxException e) {
            isValidUri = false;
        }
        assertThat("namespace must remain a valid RFC 3986 URI even when the configured "
                + "destination name itself contains '|'", isValidUri, is(true));
    }

    @Override
    protected RouteBuilder createRouteBuilder() throws Exception {
        return new RouteBuilder() {
            @Override
            public void configure() throws Exception {
                from("direct:start").to("sap-idoc-destination:" + TEST_DEST + ":" + TEST_IDOC_TYPE + ":"
                        + TEST_IDOC_TYPE_EXTENSION + ":" + TEST_SYSTEM_RELEASE + ":" + TEST_APPLICATION_RELEASE
                        + "?useDestinationNameForNamespace=true").to("mock:result");
            }
        };
    }

}
