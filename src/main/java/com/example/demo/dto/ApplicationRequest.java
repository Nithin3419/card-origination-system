package com.example.demo.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class ApplicationRequest {

    @NotBlank(message = "applicantName is required")
    @Size(max = 100, message = "applicantName must not exceed 100 characters")
    private String applicantName;

    @NotBlank(message = "email is required")
    @Email(message = "email must be a valid email address")
    @Size(max = 150, message = "email must not exceed 150 characters")
    private String email;

    @NotBlank(message = "nationalId is required")
    @Size(max = 50, message = "nationalId must not exceed 50 characters")
    private String nationalId;

    @NotNull(message = "annualIncome is required")
    @PositiveOrZero(message = "annualIncome must be zero or positive")
    private BigDecimal annualIncome;

    @NotNull(message = "creditScore is required")
    @Min(value = 300, message = "creditScore must be at least 300")
    @Max(value = 850, message = "creditScore must be at most 850")
    private Integer creditScore;

    public ApplicationRequest() {
    }

    public String getApplicantName() {
        return applicantName;
    }

    public void setApplicantName(String applicantName) {
        this.applicantName = applicantName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getNationalId() {
        return nationalId;
    }

    public void setNationalId(String nationalId) {
        this.nationalId = nationalId;
    }

    public BigDecimal getAnnualIncome() {
        return annualIncome;
    }

    public void setAnnualIncome(BigDecimal annualIncome) {
        this.annualIncome = annualIncome;
    }

    public Integer getCreditScore() {
        return creditScore;
    }

    public void setCreditScore(Integer creditScore) {
        this.creditScore = creditScore;
    }
}