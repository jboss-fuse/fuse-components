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
import org.fusesource.camel.component.sap.model.rfc.Structure;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import com.sap.conn.jco.JCoDestinationManager;

/**
 * Reproduces: since SAP JCo 3.1.14, the live repository name JCo reports for
 * a connected destination is "{@code <system-id>|<installation-number>}",
 * e.g. "E10|0123456789", where the installation number is determined by the
 * backend SAP system and cannot be configured in Camel.
 * {@code RfcUtil.createInstance(JCoRepository, ...)} concatenates
 * {@code repository.getName()} straight into the namespace with no
 * validation or encoding, so the resulting namespace is not a legal URI
 * under RFC 3986: '|' is neither an unreserved ({@code ALPHA / DIGIT / "-" /
 * "." / "_" / "~"}) nor a reserved ({@code gen-delims / sub-delims})
 * character, so it must be percent-encoded to appear literally in a URI.
 * Camel-sap does not encode it, breaking any consumer that parses the
 * namespace strictly (e.g. via {@code java.net.URI}).
 *
 * @see SapSynchronousRfcDestinationNamespaceTest
 */
public class SapSynchronousRfcDestinationNamespaceEncodingTest extends SapRfcTestSupport {

    @Override
    public void setupResources() throws Exception {
        super.setupResources();

        MockedStatic<JCoDestinationManager> helper = Mockito.mockStatic(JCoDestinationManager.class);
        helper.when(() -> JCoDestinationManager.getDestination(DESTINATION_NAME)).thenReturn(mockDestination);
    }

    @Test
    public void testNamespaceIsNotValidUriForJCo314StyleRepositoryName() throws Exception {

        // Given a destination whose underlying JCo repository reports the
        // post-3.1.14 "<system-id>|<installation-number>" identity
        String jco314SystemIdentity = "E10|0123456789";
        when(mockRepository.getName()).thenReturn(jco314SystemIdentity);

        SapSynchronousRfcDestinationEndpoint endpoint = context.getEndpoint(
                "sap-srfc-destination:" + DESTINATION_NAME + ":" + FUNCTION_MODULE_NAME,
                SapSynchronousRfcDestinationEndpoint.class);

        // When
        Structure request = endpoint.createRequest();
        String actualNamespace = request.eClass().getEPackage().getNsURI();

        // Then
        boolean isValidUri;
        try {
            new URI(actualNamespace);
            isValidUri = true;
        } catch (URISyntaxException e) {
            isValidUri = false;
        }

        assertThat("Namespace '" + actualNamespace + "' must be a valid RFC 3986 URI, but the unescaped '|' carried "
                + "over from the JCo repository name makes it invalid", isValidUri, is(true));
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
