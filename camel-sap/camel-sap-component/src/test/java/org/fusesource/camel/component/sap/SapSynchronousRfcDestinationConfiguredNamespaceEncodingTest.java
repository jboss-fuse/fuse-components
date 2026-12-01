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
import org.fusesource.camel.component.sap.model.rfc.RfcPackage;
import org.fusesource.camel.component.sap.model.rfc.Structure;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import com.sap.conn.jco.JCoDestinationManager;

/**
 * CEQ-16297: the encoding fix is not specific to values JCo happens to
 * report. With {@code useDestinationNameForNamespace=true}, the namespace
 * key is the configured destination name -- and if that name itself contains
 * a character illegal in a URI, it must still come out percent-encoded,
 * exactly as the live-repository-name path already does in
 * {@link SapSynchronousRfcDestinationNamespaceEncodingTest}.
 *
 * @see SapSynchronousRfcDestinationConfiguredNamespaceTest
 * @see SapSynchronousRfcDestinationNamespaceEncodingTest
 */
public class SapSynchronousRfcDestinationConfiguredNamespaceEncodingTest extends SapRfcTestSupport {

    private static final String UNSAFE_DESTINATION_NAME = DESTINATION_NAME + "|01";

    @Override
    public void setupResources() throws Exception {
        super.setupResources();

        MockedStatic<JCoDestinationManager> helper = Mockito.mockStatic(JCoDestinationManager.class);
        helper.when(() -> JCoDestinationManager.getDestination(DESTINATION_NAME)).thenReturn(mockDestination);
        helper.when(() -> JCoDestinationManager.getDestination(UNSAFE_DESTINATION_NAME)).thenReturn(mockDestination);
    }

    @Test
    public void testConfiguredNamespaceIsEncodedWhenTheDestinationNameItselfIsUnsafe() throws Exception {

        // Given: a live repository name that must be ignored once opted in, and an
        // endpoint whose configured destination name itself needs percent-encoding
        when(mockRepository.getName()).thenReturn("E10");

        SapSynchronousRfcDestinationEndpoint endpoint = context.getEndpoint(
                "sap-srfc-destination:" + DESTINATION_NAME + ":" + FUNCTION_MODULE_NAME + "?useDestinationNameForNamespace=true",
                SapSynchronousRfcDestinationEndpoint.class);
        endpoint.setDestinationName(UNSAFE_DESTINATION_NAME);

        // When
        Structure request = endpoint.createRequest();
        String actualNamespace = request.eClass().getEPackage().getNsURI();

        // Then
        String expectedNamespace = RfcPackage.eNS_URI + "/TEST_DEST%7C01/" + FUNCTION_MODULE_NAME;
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
                from("direct:start").to("sap-srfc-destination:" + DESTINATION_NAME + ":" + FUNCTION_MODULE_NAME + "?useDestinationNameForNamespace=true").to("mock:result");
            }
        };
    }

}
