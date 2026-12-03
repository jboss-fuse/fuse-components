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
import org.fusesource.camel.component.sap.model.idoc.DocumentList;
import org.fusesource.camel.component.sap.model.idoc.IdocPackage;
import org.fusesource.camel.component.sap.model.idoc.impl.DocumentListImpl;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import com.sap.conn.idoc.jco.JCoIDoc;
import com.sap.conn.jco.JCoDestinationManager;

/**
 * Coverage follow-up: {@code SapQueuedIDocListDestinationEndpoint.createDocumentList()}
 * duplicates (rather than inherits) the same one-line
 * {@code IDocUtil.createDocumentList(repository, resolveNamespaceKey(repository), ...)}
 * call already covered for {@link SapTransactionalIDocDestinationEndpoint}'s
 * single-document {@code createDocument()}. Since it is not shared code, a
 * future edit localized to this one class could silently drop
 * {@code resolveNamespaceKey} without any existing test noticing. This
 * verifies both the default and opted-in paths here directly.
 *
 * @see SapTransactionalIDocDestinationNamespaceTest
 * @see SapTransactionalIDocDestinationConfiguredNamespaceTest
 */
public class SapQueuedIDocListDestinationNamespaceTest extends SapIDocTestSupport {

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
    public void testCreateDocumentListUsesLiveRepositoryNameByDefaultAndConfiguredDestinationNameWhenOptedIn() throws Exception {

        String liveSapSystemId = "E10";
        when(mockIDocRepository.getName()).thenReturn(liveSapSystemId);

        SapQueuedIDocListDestinationEndpoint defaultEndpoint = context.getEndpoint(
                "sap-qidoclist-destination:" + TEST_DEST + ":" + TEST_QUEUE + ":" + TEST_IDOC_TYPE + ":" + TEST_IDOC_TYPE_EXTENSION
                        + ":" + TEST_SYSTEM_RELEASE + ":" + TEST_APPLICATION_RELEASE,
                SapQueuedIDocListDestinationEndpoint.class);
        SapQueuedIDocListDestinationEndpoint configuredEndpoint = context.getEndpoint(
                "sap-qidoclist-destination:" + TEST_DEST + ":" + TEST_QUEUE + ":" + TEST_IDOC_TYPE + ":" + TEST_IDOC_TYPE_EXTENSION
                        + ":" + TEST_SYSTEM_RELEASE + ":" + TEST_APPLICATION_RELEASE + "?useDestinationNameForNamespace=true",
                SapQueuedIDocListDestinationEndpoint.class);

        String defaultNamespace = IdocPackage.eNS_URI + "/" + liveSapSystemId + "/" + TEST_IDOC_TYPE + "/"
                + TEST_IDOC_TYPE_EXTENSION + "/" + TEST_SYSTEM_RELEASE + "/" + TEST_APPLICATION_RELEASE;
        String configuredNamespace = IdocPackage.eNS_URI + "/" + TEST_DEST + "/" + TEST_IDOC_TYPE + "/"
                + TEST_IDOC_TYPE_EXTENSION + "/" + TEST_SYSTEM_RELEASE + "/" + TEST_APPLICATION_RELEASE;
        assertThat("the two namespaces under test must actually be different, or this test proves nothing",
                configuredNamespace, is(not(defaultNamespace)));

        DocumentList defaultDocumentList = defaultEndpoint.createDocumentList();
        DocumentList configuredDocumentList = configuredEndpoint.createDocumentList();

        assertThat("default-path document list must be namespaced by the live system identity",
                ((DocumentListImpl) defaultDocumentList).getRootSegmentClass().getEPackage().getNsURI(), is(defaultNamespace));
        assertThat("opted-in document list must be namespaced by the configured destination name",
                ((DocumentListImpl) configuredDocumentList).getRootSegmentClass().getEPackage().getNsURI(), is(configuredNamespace));
    }

    @Override
    protected RouteBuilder createRouteBuilder() throws Exception {
        return new RouteBuilder() {
            @Override
            public void configure() throws Exception {
                from("direct:start")
                        .to("sap-qidoclist-destination:" + TEST_DEST + ":" + TEST_QUEUE + ":" + TEST_IDOC_TYPE + ":"
                                + TEST_IDOC_TYPE_EXTENSION + ":" + TEST_SYSTEM_RELEASE + ":" + TEST_APPLICATION_RELEASE)
                        .to("sap-qidoclist-destination:" + TEST_DEST + ":" + TEST_QUEUE + ":" + TEST_IDOC_TYPE + ":"
                                + TEST_IDOC_TYPE_EXTENSION + ":" + TEST_SYSTEM_RELEASE + ":" + TEST_APPLICATION_RELEASE
                                + "?useDestinationNameForNamespace=true")
                        .to("mock:result");
            }
        };
    }

}
