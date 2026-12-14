package com.gym.service;

import com.gym.dao.PaymentDAO;
import com.gym.model.Member;
import com.gym.model.Payment;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Simüle edilmiş ödeme doğrulama, kayıt ve kasa özet servisi.
 */
@Service
public class PaymentService {

    private final PaymentDAO paymentDAO;

    public PaymentService(PaymentDAO paymentDAO) {
        this.paymentDAO = paymentDAO;
    }

    public String normalizePaymentMethod(String rawMethod) {
        if (rawMethod != null && "CARD".equalsIgnoreCase(rawMethod.trim())) {
            return "CARD";
        }
        return "CASH";
    }

    /**
     * Kart ödemesi seçildiyse form alanlarını doğrular ve kartın son 4 hanesini döndürür.
     */
    public String validateCardPaymentAndGetLast4(String paymentMethod,
                                                 String cardHolderName,
                                                 String cardNumber,
                                                 String cardExpiry,
                                                 String cardCvv) {
        if (!"CARD".equalsIgnoreCase(paymentMethod)) {
            return null;
        }
        if (cardHolderName == null || cardHolderName.trim().length() < 3) {
            throw new IllegalArgumentException("Kart üzerindeki isim eksiksiz girilmelidir.");
        }
        String digits = cardNumber == null ? "" : cardNumber.replaceAll("\\D", "");
        if (digits.length() != 16) {
            throw new IllegalArgumentException("Kart numarası 16 haneli olmalıdır.");
        }
        if (cardExpiry == null || !cardExpiry.trim().matches("^(0[1-9]|1[0-2])/\\d{2}$")) {
            throw new IllegalArgumentException("Son kullanma tarihi AA/YY formatında olmalıdır (Örn: 08/28).");
        }
        String cvvDigits = cardCvv == null ? "" : cardCvv.replaceAll("\\D", "");
        if (cvvDigits.length() < 3 || cvvDigits.length() > 4) {
            throw new IllegalArgumentException("CVV kodu 3 veya 4 haneli olmalıdır.");
        }
        return digits.substring(12);
    }

    public String buildPackageDisplayName(int paidMonths, int bonusMonths, String campaignName) {
        String label = (campaignName == null || campaignName.isBlank()) ? "Standart Üyelik" : campaignName.trim();
        if (bonusMonths > 0) {
            return paidMonths + "+" + bonusMonths + " Ay — " + label;
        }
        return paidMonths + " Ay — " + label;
    }

    public Payment recordPayment(Member member,
                                 String transactionType,
                                 String paymentMethod,
                                 String cardHolderName,
                                 String cardLast4) throws SQLException {
        Payment payment = new Payment();
        payment.setMemberId(member.getId());
        payment.setMemberName(member.getFullName());
        payment.setPackageName(buildPackageDisplayName(
                member.getMembershipMonths(),
                member.getBonusMonths(),
                member.getCampaignName()
        ));
        payment.setMembershipMonths(member.getMembershipMonths());
        payment.setCampaignCode(member.getCampaignCode());
        payment.setTransactionType(transactionType);
        payment.setAmount(member.getFinalPrice());
        payment.setPaymentMethod(normalizePaymentMethod(paymentMethod));
        if ("CARD".equals(payment.getPaymentMethod())) {
            payment.setCardHolderName(cardHolderName != null ? cardHolderName.trim() : null);
            payment.setCardLast4(cardLast4);
        }
        return paymentDAO.save(payment);
    }

    public Map<String, Object> getPaymentsDashboard(String methodFilter) throws SQLException {
        PaymentDAO.PaymentSummary summary = paymentDAO.getSummary();
        List<Payment> payments = paymentDAO.findAll(methodFilter);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("totalRevenue", Math.round(summary.totalRevenue() * 100.0) / 100.0);
        resp.put("cashTotal", Math.round(summary.cashTotal() * 100.0) / 100.0);
        resp.put("cardTotal", Math.round(summary.cardTotal() * 100.0) / 100.0);
        resp.put("totalCount", summary.totalCount());
        resp.put("cashCount", summary.cashCount());
        resp.put("cardCount", summary.cardCount());
        resp.put("payments", payments);
        return resp;
    }

    public PaymentDAO.PaymentSummary getSummary() throws SQLException {
        return paymentDAO.getSummary();
    }

    public void deletePayment(Long id) throws SQLException {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Geçersiz ödeme kaydı kimliği.");
        }
        boolean deleted = paymentDAO.deleteById(id);
        if (!deleted) {
            throw new NoSuchElementException("Silinecek ödeme kaydı bulunamadı (ID: " + id + ").");
        }
    }
}
