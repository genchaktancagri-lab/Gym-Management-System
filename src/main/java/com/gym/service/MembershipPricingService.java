package com.gym.service;

import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Üyelik sürelerine göre ücretlendirme ve kampanya hesaplama servisi.
 * Desteklenen kampanyalar: Standart, 3+1 Ay, 6+2 Ay, Öğrenci (%25), Öğrenci 3+1 Süper, Gündüz (%15).
 */
@Service
public class MembershipPricingService {

    public static final Map<Integer, Double> BASE_PRICES = Map.of(
            1, 1500.0,
            3, 4000.0,
            6, 7200.0,
            12, 12600.0
    );

    public record PricingCalculation(
            int paidMonths,
            int bonusMonths,
            int totalMonths,
            String campaignCode,
            String campaignName,
            double basePrice,
            double discountAmount,
            double finalPrice,
            String description
    ) {}

    public record CampaignInfo(
            String code,
            String name,
            String badge,
            String description,
            Integer fixedMonths,
            int bonusMonths,
            int discountPercent
    ) {}

    public PricingCalculation calculate(int requestedMonths, String rawCampaignCode) {
        String code = (rawCampaignCode == null || rawCampaignCode.isBlank())
                ? "STANDARD"
                : rawCampaignCode.trim().toUpperCase();

        int paidMonths = BASE_PRICES.containsKey(requestedMonths) ? requestedMonths : 1;
        int bonusMonths = 0;
        int discountPercent = 0;
        String campaignName = "Standart Üyelik";
        String description = "Tüm saatlerde sınırsız salon kullanımı";

        switch (code) {
            case "CAMP_3_PLUS_1" -> {
                paidMonths = 3;
                bonusMonths = 1;
                campaignName = "3+1 Ay Kampanyası";
                description = "3 aylık ücret öde, 1 ay hediye! Toplam 4 ay kullanım.";
            }
            case "CAMP_6_PLUS_2" -> {
                paidMonths = 6;
                bonusMonths = 2;
                campaignName = "6+2 Ay Kampanyası";
                description = "6 aylık ücret öde, 2 ay hediye! Toplam 8 ay kullanım.";
            }
            case "STUDENT" -> {
                discountPercent = 25;
                campaignName = "Öğrenci Paketi (%25 İndirim)";
                description = "Öğrenci kimliği ile seçilen tüm paketlerde %25 indirim.";
            }
            case "STUDENT_3_PLUS_1" -> {
                paidMonths = 3;
                bonusMonths = 1;
                discountPercent = 25;
                campaignName = "Öğrenci 3+1 Süper Paket";
                description = "3 aylık pakette %25 öğrenci indirimi + 1 ay hediye (Toplam 4 Ay).";
            }
            case "EARLY_BIRD" -> {
                discountPercent = 15;
                campaignName = "Gündüz Paketi (%15 İndirim)";
                description = "07:00 - 16:00 arası kullanıma özel %15 avantajlı paket.";
            }
            default -> {
                code = "STANDARD";
            }
        }

        double basePrice = BASE_PRICES.getOrDefault(paidMonths, 1500.0);
        double discountAmount = Math.round((basePrice * discountPercent) / 100.0);
        double finalPrice = Math.max(0.0, basePrice - discountAmount);

        return new PricingCalculation(
                paidMonths,
                bonusMonths,
                paidMonths + bonusMonths,
                code,
                campaignName,
                basePrice,
                discountAmount,
                finalPrice,
                description
        );
    }

    public Map<String, Object> getPricingCatalog() {
        Map<String, Object> catalog = new LinkedHashMap<>();

        Map<Integer, Double> sortedPrices = new LinkedHashMap<>();
        sortedPrices.put(1, BASE_PRICES.get(1));
        sortedPrices.put(3, BASE_PRICES.get(3));
        sortedPrices.put(6, BASE_PRICES.get(6));
        sortedPrices.put(12, BASE_PRICES.get(12));
        catalog.put("basePrices", sortedPrices);

        List<CampaignInfo> campaigns = List.of(
                new CampaignInfo("STANDARD", "Standart Üyelik", "Standart",
                        "Seçilen ay süresi kadar tam zamanlı sınırsız salon kullanımı.", null, 0, 0),
                new CampaignInfo("CAMP_3_PLUS_1", "3+1 Ay Kampanyası", "+1 Ay Hediye",
                        "3 aylık paket ücretine (₺4.000) toplam 4 ay üyelik!", 3, 1, 0),
                new CampaignInfo("CAMP_6_PLUS_2", "6+2 Ay Kampanyası", "+2 Ay Hediye",
                        "6 aylık paket ücretine (₺7.200) toplam 8 ay üyelik!", 6, 2, 0),
                new CampaignInfo("STUDENT", "Öğrenci Paketi (%25 İndirim)", "%25 İndirim",
                        "1, 3, 6 veya 12 aylık tüm paketlerde %25 öğrenci indirimi.", null, 0, 25),
                new CampaignInfo("STUDENT_3_PLUS_1", "Öğrenci 3+1 Süper Paket", "%25 + 1 Ay",
                        "Öğrencilere özel ₺3.000'ye tam 4 aylık (3+1) üyelik!", 3, 1, 25),
                new CampaignInfo("EARLY_BIRD", "Gündüz (Off-Peak) Paketi (%15)", "%15 İndirim",
                        "07:00 - 16:00 saatleri arası kullanıma özel %15 indirim.", null, 0, 15)
        );
        catalog.put("campaigns", campaigns);
        return catalog;
    }
}
