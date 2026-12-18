package org.kopi.ebics.session;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DefaultConfigurationTest {

    /**
     * Since 2.0.0 the client only speaks EBICS 3.0, so every request carries the H005 namespace.
     * The default protocol version is written to the Version attribute of the requests and must
     * match that namespace, otherwise banks reject INI, HIA and all later requests.
     */
    @Test
    void defaultsToEbics30ProtocolVersion(@TempDir File rootDir) {
        var configuration = new DefaultConfiguration(rootDir, new Properties());

        assertEquals("H005", configuration.getVersion());
    }
}
