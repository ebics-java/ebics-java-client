package org.kopi.ebics.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;

import org.junit.jupiter.api.Test;
import org.kopi.ebics.client.EbicsUploadParams;
import org.kopi.ebics.client.EbicsUploadParams.OrderParams;
import org.kopi.ebics.client.EbicsUploadParams.SignatureMode;
import org.kopi.ebics.schema.h005.EbicsRequestDocument;

class BtuSignatureModeTest {

    @Test
    void includesAnEmptyFlagForAFullySignedUpload() throws Exception {
        var params = new OrderParams("SDD", "AT", "COR", "pain.008", null,
            SignatureMode.ALL_SIGNATURES_INCLUDED);
        var btu = EbicsXmlFactory.createBTUParams(params);
        assertTrue(btu.validate());
        assertTrue(btu.isSetSignatureFlag());
        assertFalse(btu.getSignatureFlag().isSetRequestEDS());
        assertFalse(btu.getService().getMsgName().isSetVersion());

        var session = TestSessions.stubSession();
        var bankKey = KeyPairGenerator.getInstance("RSA").generateKeyPair().getPublic();
        when(session.getBankE002Key()).thenReturn((RSAPublicKey) bankKey);
        when(session.getConfiguration().getSignatureVersion()).thenReturn("A005");
        byte[] data = {1, 2, 3};
        when(session.getUser().sign(data)).thenReturn(new byte[256]);

        var upload = new UploadInitializationRequestElement(session, () -> "BTU",
            new EbicsUploadParams(null, params), data);
        upload.buildInitialization();

        var request = ((EbicsRequestDocument) upload.document).getEbicsRequest();
        var details = request.getHeader().getStatic().getOrderDetails();
        assertEquals("BTU", details.getAdminOrderType().getStringValue());
        assertFalse(details.isSetOrderID());
        var orderParams = details.selectChildren("urn:org:ebics:H005", "BTUOrderParams");
        assertEquals(1, orderParams.length);
        var signature = orderParams[0].selectChildren("urn:org:ebics:H005", "SignatureFlag");
        assertEquals(1, signature.length);
        assertFalse(signature[0].xmlText().contains("requestEDS"));
    }

    @Test
    void falseStillOmitsTheFlag() {
        var params = new OrderParams("MCT", "CH", null, "pain.001", "03", false);
        assertEquals(SignatureMode.EXTERNAL, params.signatureMode());
        assertFalse(params.signatureFlag());
        var btu = EbicsXmlFactory.createBTUParams(params);
        assertTrue(btu.validate());
        assertFalse(btu.isSetSignatureFlag());
        assertFalse(EbicsXmlFactory.createBTUParams("MCT", "CH", null, "pain.001", "03", false)
            .isSetSignatureFlag());
    }

    @Test
    void trueStillRequestsDistributedSignatures() {
        var params = new OrderParams("MCT", "CH", null, "pain.001", "03", true);
        assertEquals(SignatureMode.REQUEST_EDS, params.signatureMode());
        assertTrue(params.signatureFlag());
        var btu = EbicsXmlFactory.createBTUParams(params);
        assertTrue(btu.validate());
        assertTrue(btu.getSignatureFlag().getRequestEDS());
        assertTrue(EbicsXmlFactory.createBTUParams("MCT", "CH", null, "pain.001", "03", true)
            .getSignatureFlag().getRequestEDS());
    }

    @Test
    void rejectsAMissingMode() {
        assertThrows(NullPointerException.class,
            () -> new OrderParams("SDD", "AT", "COR", "pain.008", null, null));
    }
}
