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
import static org.hamcrest.Matchers.not;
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
 * CEQ-16297: IDoc-side counterpart of
 * {@link SapSynchronousRfcDestinationNamespaceCachingTest}. The default
 * (live-repository-name) and opted-in namespaces for the same destination
 * are distinct entries in the shared, static {@code EPackage.Registry}
 * ({@code IDocUtil} uses {@code Util.registry}, the same registry instance
 * as the RFC side); this verifies they do not collide regardless of call
 * order.
 *
 * @see SapTransactionalIDocDestinationNamespaceTest
 * @see SapTransactionalIDocDestinationConfiguredNamespaceTest
 */
public class SapTransactionalIDocDestinationNamespaceCachingTest extends SapIDocTestSupport {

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
    public void testDefaultAndConfiguredNamespacesDoNotCollideInTheSharedEPackageRegistry() throws Exception {

        String liveSapSystemId = "E10";
        when(mockIDocRepository.getName()).thenReturn(liveSapSystemId);

        SapTransactionalIDocDestinationEndpoint defaultEndpoint = context.getEndpoint(
                "sap-idoc-destination:" + TEST_DEST + ":" + TEST_IDOC_TYPE + ":" + TEST_IDOC_TYPE_EXTENSION + ":"
                        + TEST_SYSTEM_RELEASE + ":" + TEST_APPLICATION_RELEASE,
                SapTransactionalIDocDestinationEndpoint.class);
        SapTransactionalIDocDestinationEndpoint configuredEndpoint = context.getEndpoint(
                "sap-idoc-destination:" + TEST_DEST + ":" + TEST_IDOC_TYPE + ":" + TEST_IDOC_TYPE_EXTENSION + ":"
                        + TEST_SYSTEM_RELEASE + ":" + TEST_APPLICATION_RELEASE + "?useDestinationNameForNamespace=true",
                SapTransactionalIDocDestinationEndpoint.class);

        String defaultNamespace = IdocPackage.eNS_URI + "/" + liveSapSystemId + "/" + TEST_IDOC_TYPE + "/"
                + TEST_IDOC_TYPE_EXTENSION + "/" + TEST_SYSTEM_RELEASE + "/" + TEST_APPLICATION_RELEASE;
        String configuredNamespace = IdocPackage.eNS_URI + "/" + TEST_DEST + "/" + TEST_IDOC_TYPE + "/"
                + TEST_IDOC_TYPE_EXTENSION + "/" + TEST_SYSTEM_RELEASE + "/" + TEST_APPLICATION_RELEASE;
        assertThat("the two namespaces under test must actually be different, or this test proves nothing",
                configuredNamespace, is(not(defaultNamespace)));

        // When: interleave calls on both endpoints, including repeats, against the
        // very same live repository.
        Segment firstDefaultSegment = defaultEndpoint.createDocument().getRootSegment();
        Segment firstConfiguredSegment = configuredEndpoint.createDocument().getRootSegment();
        Segment secondConfiguredSegment = configuredEndpoint.createDocument().getRootSegment();
        Segment secondDefaultSegment = defaultEndpoint.createDocument().getRootSegment();

        // Then
        assertThat("default-path document must be namespaced by the live system identity",
                firstDefaultSegment.eClass().getEPackage().getNsURI(), is(defaultNamespace));
        assertThat("opted-in document must be namespaced by the configured destination name",
                firstConfiguredSegment.eClass().getEPackage().getNsURI(), is(configuredNamespace));
        assertThat("repeating the opted-in call must return the same, unpolluted namespace",
                secondConfiguredSegment.eClass().getEPackage().getNsURI(), is(configuredNamespace));
        assertThat("repeating the default-path call must return the same, unpolluted namespace",
                secondDefaultSegment.eClass().getEPackage().getNsURI(), is(defaultNamespace));
    }

    @Override
    protected RouteBuilder createRouteBuilder() throws Exception {
        return new RouteBuilder() {
            @Override
            public void configure() throws Exception {
                from("direct:start")
                        .to("sap-idoc-destination:" + TEST_DEST + ":" + TEST_IDOC_TYPE + ":" + TEST_IDOC_TYPE_EXTENSION
                                + ":" + TEST_SYSTEM_RELEASE + ":" + TEST_APPLICATION_RELEASE)
                        .to("sap-idoc-destination:" + TEST_DEST + ":" + TEST_IDOC_TYPE + ":" + TEST_IDOC_TYPE_EXTENSION
                                + ":" + TEST_SYSTEM_RELEASE + ":" + TEST_APPLICATION_RELEASE + "?useDestinationNameForNamespace=true")
                        .to("mock:result");
            }
        };
    }

}
