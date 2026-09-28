package com.example.takeout.server.ordering.internal;

import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.model.payment.MockPaymentCallbackRequest;
import com.example.takeout.server.shared.PaymentProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class PaymentSignatureService {
    private static final String ALGORITHM = "HmacSHA256";

    private final byte[] secret;

    public PaymentSignatureService(PaymentProperties properties) {
        this.secret = properties.callbackSecret().getBytes(StandardCharsets.UTF_8);
    }

    public String sign(MockPaymentCallbackRequest request) {
        String payload = request.paymentNumber()
                + "\n" + request.providerTransactionId()
                + "\n" + request.amount().setScale(2).toPlainString();
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret, ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("payment signature algorithm is unavailable", exception);
        }
    }

    public void verify(MockPaymentCallbackRequest request, String providedSignature) {
        byte[] expected = sign(request).getBytes(StandardCharsets.US_ASCII);
        byte[] provided = providedSignature == null
                ? new byte[0]
                : providedSignature.trim().getBytes(StandardCharsets.US_ASCII);
        if (!MessageDigest.isEqual(expected, provided)) {
            throw new BusinessException(
                    ErrorCode.UNAUTHORIZED,
                    "invalid payment callback signature"
            );
        }
    }
}
