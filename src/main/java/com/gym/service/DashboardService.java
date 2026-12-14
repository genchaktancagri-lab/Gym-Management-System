package com.gym.service;

import com.gym.dao.MemberDAO;
import com.gym.dao.TrainerDAO;
import com.gym.model.Member;
import com.gym.model.Trainer;
import com.gym.model.dto.DashboardStats;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private final MemberDAO memberDAO;
    private final TrainerDAO trainerDAO;
    private final PaymentService paymentService;

    public DashboardService(MemberDAO memberDAO, TrainerDAO trainerDAO, PaymentService paymentService) {
        this.memberDAO = memberDAO;
        this.trainerDAO = trainerDAO;
        this.paymentService = paymentService;
    }

    public DashboardStats getDashboardStats() throws SQLException {
        List<Member> members = memberDAO.findAll();
        List<Trainer> trainers = trainerDAO.findAll();

        int totalMembers = members.size();
        int femaleMembers = (int) members.stream().filter(m -> "KADIN".equalsIgnoreCase(m.getGender())).count();
        int maleMembers = (int) members.stream().filter(m -> "ERKEK".equalsIgnoreCase(m.getGender())).count();

        int totalTrainers = trainers.size();
        int femaleTrainers = (int) trainers.stream().filter(t -> "KADIN".equalsIgnoreCase(t.getGender())).count();
        int maleTrainers = (int) trainers.stream().filter(t -> "ERKEK".equalsIgnoreCase(t.getGender())).count();

        List<Member> expiring = members.stream()
                .filter(m -> m.isExpiringSoon() || m.isExpired())
                .sorted(Comparator.comparingLong(Member::getRemainingDays))
                .toList();

        int expiringSoonCount = (int) members.stream().filter(Member::isExpiringSoon).count();
        int expiredCount = (int) members.stream().filter(Member::isExpired).count();
        var paymentSummary = paymentService.getSummary();
        double totalRevenue = paymentSummary.totalCount() > 0
                ? paymentSummary.totalRevenue()
                : members.stream().mapToDouble(Member::getFinalPrice).sum();
        int campaignMembers = (int) members.stream()
                .filter(m -> m.getCampaignCode() != null && !"STANDARD".equalsIgnoreCase(m.getCampaignCode()))
                .count();

        Map<String, Integer> bmiDist = new LinkedHashMap<>();
        bmiDist.put("UNDERWEIGHT", 0);
        bmiDist.put("NORMAL", 0);
        bmiDist.put("OVERWEIGHT", 0);
        bmiDist.put("OBESE", 0);
        for (Member m : members) {
            if (m.getBmiCategory() != null && bmiDist.containsKey(m.getBmiCategory())) {
                bmiDist.put(m.getBmiCategory(), bmiDist.get(m.getBmiCategory()) + 1);
            }
        }

        DashboardStats stats = new DashboardStats();
        stats.setTotalMembers(totalMembers);
        stats.setFemaleMembers(femaleMembers);
        stats.setMaleMembers(maleMembers);
        stats.setTotalTrainers(totalTrainers);
        stats.setFemaleTrainers(femaleTrainers);
        stats.setMaleTrainers(maleTrainers);
        stats.setExpiringSoonCount(expiringSoonCount);
        stats.setExpiredCount(expiredCount);
        stats.setTotalRevenue(Math.round(totalRevenue * 100.0) / 100.0);
        stats.setCampaignMemberCount(campaignMembers);

        if (totalMembers > 0) {
            double fPct = Math.round((femaleMembers * 1000.0) / totalMembers) / 10.0;
            double mPct = Math.round((maleMembers * 1000.0) / totalMembers) / 10.0;
            stats.setFemalePercentage(fPct);
            stats.setMalePercentage(mPct);
        } else {
            stats.setFemalePercentage(0.0);
            stats.setMalePercentage(0.0);
        }

        stats.setBmiDistribution(bmiDist);
        stats.setTrainers(trainers);
        stats.setExpiringMembers(expiring);
        return stats;
    }
}
