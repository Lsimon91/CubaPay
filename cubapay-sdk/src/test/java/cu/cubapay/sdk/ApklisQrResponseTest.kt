package cu.cubapay.sdk

import org.junit.Assert.assertEquals
import org.junit.Test

class ApklisQrResponseTest {
    @Test fun payloadMatchesReferenceFieldOrderAndNames() {
        val qr = ApklisQrResponse("123456", "12.00", "CUP", "55512345", "1")
        assertEquals("{\"id_transaccion\": \"123456\", \"importe\": \"12.00\", \"moneda\": \"CUP\", \"numero_proveedor\": \"55512345\", \"version\": \"1\"}", qr.transfermovilPayload())
    }
    @Test fun licenseCanonicalJsonKeepsReferenceOrder() {
        val response = ApklisLicenseResponse("uuid-license", "2027-01-01T00:00:00Z")
        assertEquals("{\"license\": \"uuid-license\", \"expire_in\": \"2027-01-01T00:00:00Z\"}", response.signaturePayload())
    }
}
