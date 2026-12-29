package org.kopi.ebics.client;

import java.util.Objects;

public record EbicsUploadParams(String orderId, OrderParams orderParams) {

    /** How the bank should handle electronic signatures for a BTU order. */
    public enum SignatureMode {
        /** Authorize the order outside EBICS. */
        EXTERNAL,
        /** The order already contains all required signatures. */
        ALL_SIGNATURES_INCLUDED,
        /** Request the distributed signature queue for additional signatures. */
        REQUEST_EDS
    }

    public record OrderParams(String serviceName, String scope, String option, String messageName,
                              String messageVersion, SignatureMode signatureMode) {

        public OrderParams {
            Objects.requireNonNull(signatureMode, "signatureMode");
        }

        /** Keeps the original behavior. A true flag requests distributed signatures. */
        public OrderParams(String serviceName, String scope, String option, String messageName,
                           String messageVersion, boolean signatureFlag) {
            this(serviceName, scope, option, messageName, messageVersion,
                signatureFlag ? SignatureMode.REQUEST_EDS : SignatureMode.EXTERNAL);
        }

        /** Whether the XML includes SignatureFlag. Use signatureMode() to check for EDS. */
        public boolean signatureFlag() {
            return signatureMode != SignatureMode.EXTERNAL;
        }
    }
}
