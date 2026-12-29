package org.kopi.ebics.xml;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;

import org.ebics.s002.UserSignatureDataDocument;
import org.junit.jupiter.api.Test;
import org.kopi.ebics.client.EbicsUploadParams;
import org.kopi.ebics.client.User;
import org.kopi.ebics.schema.h005.EbicsRequestDocument;
import org.kopi.ebics.utils.Utils;

class UploadDigestTest {

    @Test
    void skipsCrLfAndCtrlZOnlyForTheDigestAndSignature() throws Exception {
        checkUpload("one\r\ntwo \tthree\nfour\rfive\u001a", "onetwo \tthreefourfive");
    }

    @Test
    void keepsAnOrderWithoutControlCharactersIntact() throws Exception {
        String order = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><test>caf\u00e9</test>";
        checkUpload(order, order);
    }

    private static void checkUpload(String original, String signed) throws Exception {
        var session = TestSessions.stubSession();
        byte[] data = original.getBytes(UTF_8);
        var bankKey = KeyPairGenerator.getInstance("RSA").generateKeyPair().getPublic();
        when(session.getBankE002Key()).thenReturn((RSAPublicKey) bankKey);
        when(session.getConfiguration().getSignatureVersion()).thenReturn("A005");
        when(session.getConfiguration().isCompressionEnabled()).thenReturn(false);
        var signer = new User(session.getUser().getPartner(), "TEST", "Test User",
            "test@example.org", "AT", "Test", null);
        when(session.getUser()).thenReturn(signer);

        var params = new EbicsUploadParams.OrderParams("SDD", "AT", "COR", "pain.008", null, true);
        var upload = new UploadInitializationRequestElement(session, () -> "BTU",
            new EbicsUploadParams(null, params), data);
        upload.buildInitialization();

        var request = ((EbicsRequestDocument) upload.document).getEbicsRequest();
        var digest = request.getBody().getDataTransfer().getDataDigest();
        assertEquals("A005", digest.getSignatureVersion());
        assertArrayEquals(MessageDigest.getInstance("SHA-256").digest(signed.getBytes(UTF_8)),
            digest.getByteArrayValue());

        var signatures = (UserSignatureDataDocument) upload.getUserSignature().document;
        var signature = signatures.getUserSignatureData().getOrderSignatureDataArray(0);
        var verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(signer.getA005PublicKey());
        verifier.update(signed.getBytes(UTF_8));
        assertTrue(verifier.verify(signature.getSignatureValue()));

        byte[] encrypted = upload.getContent(1).getContent().readAllBytes();
        assertArrayEquals(original.getBytes(UTF_8), Utils.decrypt(encrypted, upload.keySpec));
    }
}
