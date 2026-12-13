package com.example.demo.service;

import com.example.demo.dto.ApplicationRequest;
import com.example.demo.dto.ApplicationResponse;
import com.example.demo.entity.Application;
import com.example.demo.entity.ApplicationStatus;
import com.example.demo.entity.VirtualCard;
import com.example.demo.exception.DuplicateApplicationException;
import com.example.demo.repository.ApplicationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class ApplicationService {

    private static final Logger log = LoggerFactory.getLogger(ApplicationService.class);

    static final int MIN_CREDIT_SCORE = 600;
    static final BigDecimal MIN_ANNUAL_INCOME = new BigDecimal("20000");

    private final ApplicationRepository applicationRepository;
    private final CardService cardService;

    public ApplicationService(ApplicationRepository applicationRepository, CardService cardService) {
        this.applicationRepository = applicationRepository;
        this.cardService = cardService;
    }

    public ApplicationResponse submitApplication(ApplicationRequest request) {
        if (applicationRepository.existsByNationalIdAndStatus(
                request.getNationalId(), ApplicationStatus.APPROVED)) {
            throw new DuplicateApplicationException(
                    "An approved application already exists for this national ID");
        }

        Application application = toEntity(request);
        String rejectionReason = findRejectionReason(request);

        if (rejectionReason != null) {
            return reject(application, rejectionReason);
        }
        return approve(application);
    }

    private ApplicationResponse reject(Application application, String rejectionReason) {
        application.setStatus(ApplicationStatus.REJECTED);
        application.setRejectionReason(rejectionReason);
        Application saved = applicationRepository.save(application);

        log.warn("Application {} rejected: {}", saved.getId(), rejectionReason);
        return ApplicationResponse.rejected(saved.getId(), rejectionReason);
    }

    private ApplicationResponse approve(Application application) {
        application.setStatus(ApplicationStatus.APPROVED);
        Application saved = applicationRepository.save(application);

        VirtualCard card = cardService.generateCard(saved);
        log.info("Application {} approved, card {} issued", saved.getId(), card.getId());
        return ApplicationResponse.approved(
                saved.getId(), card.getId(), card.getCardTier(), card.getCreditLimit());
    }

    /**
     * Returns a human-readable rejection reason, or null when the applicant is eligible.
     */
    private String findRejectionReason(ApplicationRequest request) {
        List<String> reasons = new ArrayList<>();

        if (request.getCreditScore() < MIN_CREDIT_SCORE) {
            reasons.add("Credit score is below the minimum of " + MIN_CREDIT_SCORE);
        }
        if (request.getAnnualIncome().compareTo(MIN_ANNUAL_INCOME) < 0) {
            reasons.add("Annual income is below the minimum of " + MIN_ANNUAL_INCOME.toPlainString());
        }
        return reasons.isEmpty() ? null : String.join("; ", reasons);
    }

    private Application toEntity(ApplicationRequest request) {
        Application application = new Application();
        application.setApplicantName(request.getApplicantName());
        application.setEmail(request.getEmail());
        application.setNationalId(request.getNationalId());
        application.setAnnualIncome(request.getAnnualIncome());
        application.setCreditScore(request.getCreditScore());
        application.setStatus(ApplicationStatus.PENDING);
        return application;
    }
}