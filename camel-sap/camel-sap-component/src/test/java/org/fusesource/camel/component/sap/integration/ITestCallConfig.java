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
package org.fusesource.camel.component.sap.integration;


import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

import com.sap.conn.jco.JCoDestination;
import com.sap.conn.jco.JCoDestinationManager;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.component.mock.MockEndpoint;
import org.apache.camel.test.spring.junit5.CamelSpringTestSupport;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.xmi.impl.XMLResourceImpl;
import org.fusesource.camel.component.sap.model.rfc.RfcPackage;
import org.fusesource.camel.component.sap.model.rfc.Structure;
import org.fusesource.camel.component.sap.util.RfcUtil;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ClassPathXmlApplicationContext;

/**
 * Integration test cases for destination RFC calls.
 * 
 * @author William Collins <punkhornsw@gmail.com>
 *
 */
public class ITestCallConfig extends CamelSpringTestSupport {

	@Test
	public void testCall() throws Exception {
        MockEndpoint mock = getMockEndpoint("mock:result");
        mock.expectedMinimumMessageCount(1);    
        
        
        JCoDestination destination = JCoDestinationManager.getDestination("nplDest");
        
        Structure request = RfcUtil.getRequest(destination.getRepository(), "BAPI_FLCUST_GETLIST");
        request.put("MAX_ROWS", 1);
        
        template.sendBody("direct:getFlcustList", request);

		MockEndpoint.assertIsSatisfied(context);
        
        Structure response = mock.getExchanges().get(0).getIn().getBody(Structure.class);
        Resource res = new XMLResourceImpl();
        res.getContents().add(response);
        res.save(System.out, null);
	}

	/**
	 * Against a real SAP system, the opted-in
	 * (useDestinationNameForNamespace=true) request and response must both be
	 * namespaced by the configured destination name ("nplDest"), not the live
	 * system identity JCo reports for it -- complementing the mock-based
	 * {@code SapSynchronousRfcDestinationConfiguredNamespaceResponseTest}.
	 */
	@Test
	public void testCallWithConfiguredNamespace() throws Exception {
        MockEndpoint mock = getMockEndpoint("mock:result");
        mock.expectedMinimumMessageCount(1);

        JCoDestination destination = JCoDestinationManager.getDestination("nplDest");

        Structure request = RfcUtil.getRequest(destination.getRepository(), "nplDest", "BAPI_FLCUST_GETLIST");
        request.put("MAX_ROWS", 1);

        template.sendBody("direct:getFlcustListConfigured", request);

		MockEndpoint.assertIsSatisfied(context);

        String expectedNamespace = RfcPackage.eNS_URI + "/nplDest/BAPI_FLCUST_GETLIST";
        assertThat("request must be namespaced by the configured destination name",
                request.eClass().getEPackage().getNsURI(), is(expectedNamespace));

        Structure response = mock.getExchanges().get(0).getIn().getBody(Structure.class);
        assertThat("response for the same exchange must be namespaced identically to the request, "
                        + "not by the live SAP system identity",
                response.eClass().getEPackage().getNsURI(), is(expectedNamespace));
	}

	@Override
    protected RouteBuilder createRouteBuilder() throws Exception {
        return new RouteBuilder() {
            public void configure() {
                from("direct:getFlcustList")
                  .to("sap-srfc-destination:nplDest:BAPI_FLCUST_GETLIST")
                  .to("mock:result");
                from("direct:getFlcustListConfigured")
                  .to("sap-srfc-destination:nplDest:BAPI_FLCUST_GETLIST?useDestinationNameForNamespace=true")
                  .to("mock:result");
            }
        };
    }

	@Override
	protected ClassPathXmlApplicationContext createApplicationContext() {
		return new ClassPathXmlApplicationContext(
				"org/fusesource/camel/component/sap/integration/ITestCallConfig.xml");
	}

}
