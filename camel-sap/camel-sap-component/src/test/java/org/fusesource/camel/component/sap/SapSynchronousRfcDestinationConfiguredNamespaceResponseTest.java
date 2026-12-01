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

import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.component.mock.MockEndpoint;
import org.fusesource.camel.component.sap.model.rfc.RfcPackage;
import org.fusesource.camel.component.sap.model.rfc.Structure;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import com.sap.conn.jco.JCoDestinationManager;

/**
 * CEQ-16297 code review follow-up: {@code SapSynchronousRfcProducer} sends a
 * request and receives a response for the very same logical RFC call. Both
 * must be namespaced identically. Before this fix,
 * {@code RfcUtil.executeFunction(JCoDestination, String, Structure)} always
 * built the response via the 2-arg {@code getResponse(repository, ...)}
 * overload, which resolves to {@code repository.getName()} regardless of
 * {@code useDestinationNameForNamespace} -- so an opted-in endpoint's request
 * and response could end up in two different EMF namespaces for one
 * exchange, silently defeating the opt-in on the response side.
 *
 * @see SapSynchronousRfcDestinationConfiguredNamespaceTest
 */
public class SapSynchronousRfcDestinationConfiguredNamespaceResponseTest extends SapRfcTestSupport {

    @Override
    public void setupResources() throws Exception {
        super.setupResources();

        MockedStatic<JCoDestinationManager> helper = Mockito.mockStatic(JCoDestinationManager.class);
        helper.when(() -> JCoDestinationManager.getDestination(DESTINATION_NAME)).thenReturn(mockDestination);
    }

    @Test
    public void testResponseIsNamespacedTheSameAsTheRequestWhenOptedIn() throws Exception {

        // Given a live repository name that must be ignored on both the request
        // and the response once opted in
        when(mockRepository.getName()).thenReturn("E10");

        SapSynchronousRfcDestinationEndpoint endpoint = context.getEndpoint(
                "sap-srfc-destination:" + DESTINATION_NAME + ":" + FUNCTION_MODULE_NAME + "?useDestinationNameForNamespace=true",
                SapSynchronousRfcDestinationEndpoint.class);
        Structure request = endpoint.createRequest();

        getMockEndpoint("mock:result").expectedMessageCount(1);

        // When: the request is sent through the producer, which internally
        // builds a response structure of its own for the returned exchange
        template.sendBody("direct:start", request);

        // Then
        MockEndpoint.assertIsSatisfied(context);
        Exchange exchange = getMockEndpoint("mock:result").getExchanges().get(0);
        Structure response = exchange.getIn().getBody(Structure.class);

        String expectedNamespace = RfcPackage.eNS_URI + "/" + DESTINATION_NAME + "/" + FUNCTION_MODULE_NAME;
        String requestNamespace = request.eClass().getEPackage().getNsURI();
        String responseNamespace = response.eClass().getEPackage().getNsURI();

        assertThat("request must be namespaced by the configured destination name",
                requestNamespace, is(expectedNamespace));
        assertThat("response for the very same exchange must use the identical namespace as the "
                + "request, not the live SAP system identity", responseNamespace, is(expectedNamespace));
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
