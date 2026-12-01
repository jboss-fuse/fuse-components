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
import org.fusesource.camel.component.sap.model.rfc.RfcPackage;
import org.fusesource.camel.component.sap.model.rfc.Structure;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import com.sap.conn.jco.JCoDestinationManager;

/**
 * Regression test (CEQ-16297): by default, a sap-srfc-destination endpoint
 * must keep namespacing its request/response messages using the live SAP
 * system identity that JCo reports for the connected destination, not the
 * destination name configured in Camel. Existing deployments rely on this
 * default (undocumented as it is), so CEQ-16297 made the configured-name
 * behavior an explicit opt-in ({@code useDestinationNameForNamespace=true};
 * see {@link SapSynchronousRfcDestinationConfiguredNamespaceTest}) rather
 * than changing the default.
 *
 * @see SapSynchronousRfcDestinationConfiguredNamespaceTest
 * @see SapSynchronousRfcDestinationNamespaceEncodingTest
 */
public class SapSynchronousRfcDestinationNamespaceTest extends SapRfcTestSupport {

    @Override
    public void setupResources() throws Exception {
        super.setupResources();

        MockedStatic<JCoDestinationManager> helper = Mockito.mockStatic(JCoDestinationManager.class);
        helper.when(() -> JCoDestinationManager.getDestination(DESTINATION_NAME)).thenReturn(mockDestination);
    }

    @Test
    public void testNamespaceUsesLiveRepositoryNameByDefault() throws Exception {

        // Given a destination whose underlying JCo repository reports the live
        // SAP system ID, which has nothing to do with the destination name
        // configured in Camel
        String liveSapSystemId = "E10";
        when(mockRepository.getName()).thenReturn(liveSapSystemId);

        SapSynchronousRfcDestinationEndpoint endpoint = context.getEndpoint(
                "sap-srfc-destination:" + DESTINATION_NAME + ":" + FUNCTION_MODULE_NAME,
                SapSynchronousRfcDestinationEndpoint.class);

        // When
        Structure request = endpoint.createRequest();

        // Then
        String expectedNamespace = RfcPackage.eNS_URI + "/" + liveSapSystemId + "/" + FUNCTION_MODULE_NAME;
        String actualNamespace = request.eClass().getEPackage().getNsURI();

        assertThat("Without useDestinationNameForNamespace, sap-srfc-destination must keep namespacing by the "
                + "live SAP system identity '" + liveSapSystemId + "', not the configured destination name '"
                + DESTINATION_NAME + "', to preserve existing deployments' behavior",
                actualNamespace, is(expectedNamespace));
    }

    @Override
    protected RouteBuilder createRouteBuilder() throws Exception {
        return new RouteBuilder() {
            @Override
            public void configure() throws Exception {
                from("direct:start").to("sap-srfc-destination:" + DESTINATION_NAME + ":" + FUNCTION_MODULE_NAME).to("mock:result");
            }
        };
    }

}
