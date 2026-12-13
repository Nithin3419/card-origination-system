package com.example.demo.dto;

import com.example.demo.entity.ApplicationStatus;
import com.example.demo.entity.CardTier;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApplicationResponse {

    private Long applicationId;
    private ApplicationStatus status;
    private Long cardId;
    private CardTier cardTier;
    private Integer creditLimit;
    private String rejectionReason;

    public ApplicationResponse() {
    }

    public static ApplicationResponse approved(Long applicationId, Long cardId,
                                               CardTier cardTier, Integer creditLimit) {
        ApplicationResponse response = new ApplicationResponse();
        response.setApplicationId(applicationId);
        response.setStatus(ApplicationStatus.APPROVED);
        response.setCardId(cardId);
        response.setCardTier(cardTier);
        response.setCreditLimit(creditLimit);
        return response;
    }

    public static ApplicationResponse rejected(Long applicationId, String rejectionReason) {
        ApplicationResponse response = new ApplicationResponse();
        response.setApplicationId(applicationId);
        response.setStatus(ApplicationStatus.REJECTED);
        response.setRejectionReason(rejectionReason);
        return response;
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public void setApplicationId(Long applicationId) {
        this.applicationId = applicationId;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public void setStatus(ApplicationStatus status) {
        this.status = status;
    }

    public Long getCardId() {
        return cardId;
    }

    public void setCardId(Long cardId) {
        this.cardId = cardId;
    }

    public CardTier getCardTier() {
        return cardTier;
    }

    public void setCardTier(CardTier cardTier) {
        this.cardTier = cardTier;
    }

    public Integer getCreditLimit() {
        return creditLimit;
    }

    public void setCreditLimit(Integer creditLimit) {
        this.creditLimit = creditLimit;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }
}