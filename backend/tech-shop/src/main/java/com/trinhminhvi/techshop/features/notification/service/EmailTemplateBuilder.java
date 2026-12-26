package com.trinhminhvi.techshop.features.notification.service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

@Component
public class EmailTemplateBuilder {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private final String frontendUrl;

    public EmailTemplateBuilder(
            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.frontendUrl = frontendUrl.endsWith("/")
                ? frontendUrl.substring(0, frontendUrl.length() - 1)
                : frontendUrl;
    }

    public record EmailContent(String subject, String htmlBody) {
    }

    public EmailContent buildPasswordReset(String rawToken, LocalDateTime expiresAt) {
        String resetUrl = frontendUrl + "/reset-password?token=" + HtmlUtils.htmlEscape(rawToken);
        String expiryText = expiresAt != null ? expiresAt.format(TIME_FMT) : "15 phút";
        String subject = "[Tech Shop] Đặt lại mật khẩu";
        String body = """
                <div style="font-family:Arial,sans-serif;line-height:1.6;color:#222">
                  <h2>Yêu cầu đặt lại mật khẩu</h2>
                  <p>Bạn vừa yêu cầu đặt lại mật khẩu tài khoản Tech Shop.</p>
                  <p><a href="%s" style="display:inline-block;padding:10px 18px;background:#2563eb;color:#fff;text-decoration:none;border-radius:6px">Đặt lại mật khẩu</a></p>
                  <p>Liên kết có hiệu lực đến <strong>%s</strong> và chỉ sử dụng một lần.</p>
                  <p>Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email này.</p>
                </div>
                """.formatted(resetUrl, HtmlUtils.htmlEscape(expiryText));
        return new EmailContent(subject, body);
    }

    public EmailContent buildOrderConfirmation(String orderId, BigDecimal finalPrice) {
        String priceText = formatVnd(finalPrice);
        String subject = "[Tech Shop] Xác nhận đơn hàng #" + orderId;
        String body = """
                <div style="font-family:Arial,sans-serif;line-height:1.6;color:#222">
                  <h2>Cảm ơn bạn đã đặt hàng tại Tech Shop!</h2>
                  <p>Mã đơn hàng: <strong>%s</strong></p>
                  <p>Tổng thanh toán: <strong>%s</strong></p>
                  <p>Chúng tôi sẽ sớm xác nhận và chuẩn bị hàng cho bạn.</p>
                </div>
                """.formatted(HtmlUtils.htmlEscape(orderId), HtmlUtils.htmlEscape(priceText));
        return new EmailContent(subject, body);
    }

    public EmailContent buildShippingUpdate(String orderId, String carrierCode, String trackingCode, String status) {
        String subject = "[Tech Shop] Cập nhật giao hàng đơn #" + orderId;
        String body = """
                <div style="font-family:Arial,sans-serif;line-height:1.6;color:#222">
                  <h2>Cập nhật trạng thái vận chuyển</h2>
                  <p>Mã đơn hàng: <strong>%s</strong></p>
                  <p>Đơn vị vận chuyển: <strong>%s</strong></p>
                  <p>Mã vận đơn: <strong>%s</strong></p>
                  <p>Trạng thái mới: <strong>%s</strong></p>
                </div>
                """.formatted(
                HtmlUtils.htmlEscape(orderId),
                HtmlUtils.htmlEscape(carrierCode != null ? carrierCode : ""),
                HtmlUtils.htmlEscape(trackingCode != null ? trackingCode : ""),
                HtmlUtils.htmlEscape(status != null ? status : "")
        );
        return new EmailContent(subject, body);
    }

    private String formatVnd(BigDecimal amount) {
        if (amount == null) {
            return "0 ₫";
        }
        NumberFormat fmt = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        fmt.setMaximumFractionDigits(0);
        return fmt.format(amount) + " ₫";
    }
}
