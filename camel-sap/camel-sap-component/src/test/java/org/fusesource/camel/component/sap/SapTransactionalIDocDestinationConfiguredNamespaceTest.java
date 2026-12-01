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
 * CEQ-16297: with {@code useDestinationNameForNamespace=true}, a
 * sap-idoc-destination endpoint must namespace the IDoc documents it creates
 * using the configured destination name, instead of the live SAP system
 * identity JCo reports for the connected destination -- the IDoc-side
 * counterpart of {@link SapSynchronousRfcDestinationConfiguredNamespaceTest}.
 *
 * @see SapTransactionalIDocDestinationNamespaceTest
 */
public class SapTransactionalIDocDestinationConfiguredNamespaceTest extends SapIDocTestSupport {

    private MockedStatic<JCoDestinationManager> dest;
    private MockedStatic<JCoIDoc> idoc;

    @Override
    public void setupResources() throws Exception {
        super.setupResources();

        this.dest = Mockito.mockStatic(JCoDestinationManager.class);
        this.dest.when(() -> JCoDestinationManager.getDestination(TEST_DEST)).thenReturn(mockDestination);
        this.idoc = Mockito.mockStatic(JCoIDoc.class);
        this.idoc.when(() -> JCoIDoc.getIDocRepository(mockDestination)).thenReturn(mockIDocRepository);
    }

    @Test
    public void testNamespaceUsesConfiguredDestinationNameWhenOptedIn() throws Exception {

        // Given a destination whose underlying JCo IDoc repository reports a
        // live SAP system ID that must be ignored once opted in
        String liveSapSystemId = "E10";
        when(mockIDocRepository.getName()).thenReturn(liveSapSystemId);

        SapTransactionalIDocDestinationEndpoint endpoint = context.getEndpoint(
                "sap-idoc-destination:" + TEST_DEST + ":" + TEST_IDOC_TYPE + ":" + TEST_IDOC_TYPE_EXTENSION + ":"
                        + TEST_SYSTEM_RELEASE + ":" + TEST_APPLICATION_RELEASE + "?useDestinationNameForNamespace=true",
                SapTransactionalIDocDestinationEndpoint.class);

        // When
        Document document = endpoint.createDocument();
        Segment rootSegment = document.getRootSegment();

        // Then
        String expectedNamespace = IdocPackage.eNS_URI + "/" + TEST_DEST + "/" + TEST_IDOC_TYPE + "/"
                + TEST_IDOC_TYPE_EXTENSION + "/" + TEST_SYSTEM_RELEASE + "/" + TEST_APPLICATION_RELEASE;
        String actualNamespace = rootSegment.eClass().getEPackage().getNsURI();

        assertThat("With useDestinationNameForNamespace=true, sap-idoc-destination should namespace its IDoc "
                + "documents using the configured destination name '" + TEST_DEST + "', not the live SAP system "
                + "identity '" + liveSapSystemId + "'",
                actualNamespace, is(expectedNamespace));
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
