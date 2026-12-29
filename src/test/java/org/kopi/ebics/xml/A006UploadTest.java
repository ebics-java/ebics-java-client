package org.kopi.ebics.xml;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Security;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PSSParameterSpec;

import org.apache.xml.security.Init;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.ebics.s002.UserSignatureDataDocument;
import org.junit.jupiter.api.Test;
import org.kopi.ebics.client.EbicsUploadParams;
import org.kopi.ebics.client.User;
import org.kopi.ebics.schema.h005.EbicsRequestDocument;
import org.kopi.ebics.session.EbicsSession;

class A006UploadTest {

    @Test
    void signsTheBinaryOrderDigestWithPssAndKeepsA005Unchanged() throws Exception {
        Init.init();
        Security.addProvider(new BouncyCastleProvider());
        var session = mock(EbicsSession.class, RETURNS_DEEP_STUBS);
        var signer = new User(session.getUser().getPartner(), "TEST", "Test User",
            "test@example.org", "AT", "Test", null);
        when(session.getUser()).thenReturn(signer);
        when(signer.getPartner().getPartnerId()).thenReturn("TEST");
        byte[] bankDigest = "ab".repeat(32).getBytes(US_ASCII);
        when(signer.getPartner().getBank().getX002Digest()).thenReturn(bankDigest);
        when(signer.getPartner().getBank().getE002Digest()).thenReturn(bankDigest);
        when(session.getBankID()).thenReturn("TEST");
        when(session.getProduct().getName()).thenReturn("test");
        when(session.getProduct().getLanguage()).thenReturn("en");
        when(session.getConfiguration().getAuthenticationVersion()).thenReturn("X002");
        when(session.getConfiguration().getEncryptionVersion()).thenReturn("E002");
        when(session.getConfiguration().getSignatureVersion()).thenReturn("A006");
        when(session.getConfiguration().getVersion()).thenReturn("H005");
        when(session.getConfiguration().getRevision()).thenReturn(1);
        var bankKey = KeyPairGenerator.getInstance("RSA").generateKeyPair().getPublic();
        when(session.getBankE002Key()).thenReturn((RSAPublicKey) bankKey);

        byte[] order = "one\r\ntwo \tthree\u001a".getBytes(US_ASCII);
        byte[] normalized = "onetwo \tthree".getBytes(US_ASCII);
        byte[] expected = MessageDigest.getInstance("SHA-256").digest(normalized);
        var params = new EbicsUploadParams.OrderParams("SDD", "AT", "COR", "pain.008", null, true);
        var upload = new UploadInitializationRequestElement(session, () -> "BTU",
            new EbicsUploadParams(null, params), order);
        upload.buildInitialization();

        var signatures = (UserSignatureDataDocument) upload.getUserSignature().document;
        var signature = signatures.getUserSignatureData().getOrderSignatureDataArray(0);
        assertEquals("A006", signature.getSignatureVersion());

        // Check the order signature with the JDK provider, independently of SignatureVersion.
        var pss = Signature.getInstance("RSASSA-PSS", "SunRsaSign");
        pss.setParameter(new PSSParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, 32, 1));
        pss.initVerify(signer.getA005PublicKey());
        pss.update(expected);
        assertTrue(pss.verify(signature.getSignatureValue()));
        pss.update(normalized);
        assertFalse(pss.verify(signature.getSignatureValue()));

        var request = ((EbicsRequestDocument) upload.document).getEbicsRequest();
        var digest = request.getBody().getDataTransfer().getDataDigest();
        assertEquals("A006", digest.getSignatureVersion());
        assertArrayEquals(expected, digest.getByteArrayValue());

        var a005 = Signature.getInstance("SHA256withRSA");
        a005.initVerify(signer.getA005PublicKey());
        a005.update(normalized);
        assertTrue(a005.verify(signer.sign(order, "A005")));
    }
}
