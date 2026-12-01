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
package org.fusesource.camel.component.sap.util;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.eclipse.emf.ecore.EPackage;
import org.fusesource.camel.component.sap.model.rfc.RfcPackage;
import org.junit.jupiter.api.Test;

import com.sap.conn.jco.JCoRepository;

/**
 * CEQ-16297 code review follow-up: {@link RfcUtil#getEPackage(JCoRepository, String, String)}
 * matched {@code namespaceKey} against {@code nsURI} with
 * {@code nsURI.startsWith(eNS_URI + "/" + encodedNamespaceKey)}, with no
 * trailing {@code "/"} -- so namespaceKey {@code "E10"} would also match an
 * {@code nsURI} actually built for repository {@code "E10X"}. This predates
 * this ticket (the same pattern previously used {@code repository.getName()}
 * directly), but destination names are now arbitrary, unvalidated operator
 * input via {@code useDestinationNameForNamespace}, so a prefix collision is
 * more likely to occur in practice than when the key was always a live,
 * JCo-reported system identity.
 */
public class RfcUtilGetEPackageTest {

    private static final String FUNCTION_MODULE_NAME = "BAPI_FLCUST_GETLIST";

    @Test
    public void testNamespaceKeyThatIsOnlyAPrefixOfTheRepositorySegmentDoesNotMatch() throws Exception {

        JCoRepository repository = mock(JCoRepository.class);

        // nsURI was namespaced for repository "E10X", not "E10"
        String nsURIForE10X = RfcPackage.eNS_URI + "/E10X/" + FUNCTION_MODULE_NAME;

        EPackage ePackage = RfcUtil.getEPackage(repository, "E10", nsURIForE10X);

        assertThat("namespaceKey 'E10' must not match an nsURI actually built for repository 'E10X'",
                ePackage, is(nullValue()));
        // A false-positive prefix match would have gone on to derive a garbled
        // function module name and look it up -- proving the repository was
        // never consulted confirms the rejection happened at the prefix
        // check itself, not by coincidence of an unstubbed mock.
        verify(repository, never()).getFunctionTemplate(anyString());
    }

}
