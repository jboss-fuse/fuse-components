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
import org.fusesource.camel.component.sap.model.rfc.RfcPackage;
import org.fusesource.camel.component.sap.model.rfc.Structure;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import com.sap.conn.jco.JCoDestinationManager;

/**
 * CEQ-16297: the default (live-repository-name) and opted-in
 * (useDestinationNameForNamespace=true) namespaces for the very same
 * destination are two distinct entries in the shared, static
 * {@code EPackage.Registry}. This verifies they do not collide or overwrite
 * one another regardless of call order, since {@link RfcUtil#getEPackage}
 * only decides whether to (re)build an {@code EPackage} by looking up the
 * registry by the full (already-namespaced) nsURI string.
 *
 * @see SapSynchronousRfcDestinationNamespaceTest
 * @see SapSynchronousRfcDestinationConfiguredNamespaceTest
 */
public class SapSynchronousRfcDestinationNamespaceCachingTest extends SapRfcTestSupport {

    @Override
    public void setupResources() throws Exception {
        super.setupResources();

        MockedStatic<JCoDestinationManager> helper = Mockito.mockStatic(JCoDestinationManager.class);
        helper.when(() -> JCoDestinationManager.getDestination(DESTINATION_NAME)).thenReturn(mockDestination);
    }

    @Test
    public void testDefaultAndConfiguredNamespacesDoNotCollideInTheSharedEPackageRegistry() throws Exception {

        String liveSapSystemId = "E10";
        when(mockRepository.getName()).thenReturn(liveSapSystemId);

        SapSynchronousRfcDestinationEndpoint defaultEndpoint = context.getEndpoint(
                "sap-srfc-destination:" + DESTINATION_NAME + ":" + FUNCTION_MODULE_NAME,
                SapSynchronousRfcDestinationEndpoint.class);
        SapSynchronousRfcDestinationEndpoint configuredEndpoint = context.getEndpoint(
                "sap-srfc-destination:" + DESTINATION_NAME + ":" + FUNCTION_MODULE_NAME + "?useDestinationNameForNamespace=true",
                SapSynchronousRfcDestinationEndpoint.class);

        String defaultNamespace = RfcPackage.eNS_URI + "/" + liveSapSystemId + "/" + FUNCTION_MODULE_NAME;
        String configuredNamespace = RfcPackage.eNS_URI + "/" + DESTINATION_NAME + "/" + FUNCTION_MODULE_NAME;
        assertThat("the two namespaces under test must actually be different, or this test proves nothing",
                configuredNamespace, is(not(defaultNamespace)));

        // When: interleave calls on both endpoints, including repeats, against the
        // very same live repository -- a stale or miskeyed cache entry would show
        // up as one endpoint's namespace leaking into the other's.
        Structure firstDefaultRequest = defaultEndpoint.createRequest();
        Structure firstConfiguredRequest = configuredEndpoint.createRequest();
        Structure secondConfiguredRequest = configuredEndpoint.createRequest();
        Structure secondDefaultRequest = defaultEndpoint.createRequest();

        // Then
        assertThat("default-path request must be namespaced by the live system identity",
                firstDefaultRequest.eClass().getEPackage().getNsURI(), is(defaultNamespace));
        assertThat("opted-in request must be namespaced by the configured destination name",
                firstConfiguredRequest.eClass().getEPackage().getNsURI(), is(configuredNamespace));
        assertThat("repeating the opted-in call must return the same, unpolluted namespace",
                secondConfiguredRequest.eClass().getEPackage().getNsURI(), is(configuredNamespace));
        assertThat("repeating the default-path call must return the same, unpolluted namespace",
                secondDefaultRequest.eClass().getEPackage().getNsURI(), is(defaultNamespace));
    }

    @Override
    protected RouteBuilder createRouteBuilder() throws Exception {
        return new RouteBuilder() {
            @Override
            public void configure() throws Exception {
                from("direct:start")
                        .to("sap-srfc-destination:" + DESTINATION_NAME + ":" + FUNCTION_MODULE_NAME)
                        .to("sap-srfc-destination:" + DESTINATION_NAME + ":" + FUNCTION_MODULE_NAME + "?useDestinationNameForNamespace=true")
                        .to("mock:result");
            }
        };
    }

}
