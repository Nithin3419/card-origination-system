package com.example.demo.service;

import com.example.demo.dto.ApplicationRequest;
import com.example.demo.dto.ApplicationResponse;
import com.example.demo.entity.Application;
import com.example.demo.entity.ApplicationStatus;
import com.example.demo.entity.CardTier;
import com.example.demo.entity.VirtualCard;
import com.example.demo.exception.DuplicateApplicationException;
import com.example.demo.repository.ApplicationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    private static final String NATIONAL_ID = "NID-123456";

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private CardService cardService;

    @InjectMocks
    private ApplicationService applicationService;

    // ---------- approval ----------

    @Test
    void submitApplication_approvesEligibleApplicantAndIssuesCard() {
        stubSave();
        stubCardGeneration();

        ApplicationResponse response = applicationService.submitApplication(request(720, "75000"));

        assertEquals(1L, response.getApplicationId());
        assertEquals(ApplicationStatus.APPROVED, response.getStatus());
        assertEquals(10L, response.getCardId());
        assertEquals(CardTier.PREMIUM, response.getCardTier());
        assertEquals(5000, response.getCreditLimit());
        assertNull(response.getRejectionReason());

        ArgumentCaptor<Application> captor = ArgumentCaptor.forClass(Application.class);
        verify(applicationRepository).save(captor.capture());
        assertEquals(ApplicationStatus.APPROVED, captor.getValue().getStatus());
        verify(cardService).generateCard(captor.getValue());
    }

    // ---------- rejection ----------

    @Test
    void submitApplication_rejectsWhenCreditScoreTooLow() {
        stubSave();

        ApplicationResponse response = applicationService.submitApplication(request(550, "75000"));

        assertRejectedWithReason(response, "Credit score");
        verifyNoInteractions(cardService);
    }

    @Test
    void submitApplication_rejectsWhenIncomeTooLow() {
        stubSave();

        ApplicationResponse response = applicationService.submitApplication(request(720, "15000"));

        assertRejectedWithReason(response, "Annual income");
        verifyNoInteractions(cardService);
    }

    @Test
    void submitApplication_rejectionListsBothReasonsWhenScoreAndIncomeAreLow() {
        stubSave();

        ApplicationResponse response = applicationService.submitApplication(request(500, "10000"));

        assertRejectedWithReason(response, "Credit score");
        assertTrue(response.getRejectionReason().contains("Annual income"));
        verifyNoInteractions(cardService);
    }

    @Test
    void submitApplication_persistsRejectionReasonOnEntity() {
        stubSave();

        applicationService.submitApplication(request(550, "75000"));

        ArgumentCaptor<Application> captor = ArgumentCaptor.forClass(Application.class);
        verify(applicationRepository).save(captor.capture());
        assertEquals(ApplicationStatus.REJECTED, captor.getValue().getStatus());
        assertNotNull(captor.getValue().getRejectionReason());
    }

    // ---------- boundaries ----------

    @Test
    void submitApplication_rejectsAtCreditScore599() {
        stubSave();

        ApplicationResponse response = applicationService.submitApplication(request(599, "50000"));

        assertRejectedWithReason(response, "Credit score");
        verifyNoInteractions(cardService);
    }

    @Test
    void submitApplication_approvesAtCreditScore600() {
        stubSave();
        stubCardGeneration();

        ApplicationResponse response = applicationService.submitApplication(request(600, "50000"));

        assertEquals(ApplicationStatus.APPROVED, response.getStatus());
        verify(cardService).generateCard(any(Application.class));
    }

    @Test
    void submitApplication_rejectsAtIncome19999() {
        stubSave();

        ApplicationResponse response = applicationService.submitApplication(request(700, "19999"));

        assertRejectedWithReason(response, "Annual income");
        verifyNoInteractions(cardService);
    }

    @Test
    void submitApplication_approvesAtIncome20000() {
        stubSave();
        stubCardGeneration();

        ApplicationResponse response = applicationService.submitApplication(request(700, "20000"));

        assertEquals(ApplicationStatus.APPROVED, response.getStatus());
        verify(cardService).generateCard(any(Application.class));
    }

    @Test
    void submitApplication_approvesWhenIncomeHasTrailingZerosAtThreshold() {
        stubSave();
        stubCardGeneration();

        ApplicationResponse response = applicationService.submitApplication(request(700, "20000.00"));

        assertEquals(ApplicationStatus.APPROVED, response.getStatus());
    }

    // ---------- duplicate ----------

    @Test
    void submitApplication_throwsWhenApprovedApplicationExistsForNationalId() {
        when(applicationRepository.existsByNationalIdAndStatus(NATIONAL_ID, ApplicationStatus.APPROVED))
                .thenReturn(true);

        assertThrows(DuplicateApplicationException.class,
                () -> applicationService.submitApplication(request(720, "75000")));

        verify(applicationRepository, never()).save(any(Application.class));
        verifyNoInteractions(cardService);
    }

    // ---------- helpers ----------

    private void assertRejectedWithReason(ApplicationResponse response, String expectedReasonFragment) {
        assertEquals(1L, response.getApplicationId());
        assertEquals(ApplicationStatus.REJECTED, response.getStatus());
        assertNotNull(response.getRejectionReason());
        assertTrue(response.getRejectionReason().contains(expectedReasonFragment));
        assertNull(response.getCardId());
        assertNull(response.getCardTier());
        assertNull(response.getCreditLimit());
    }

    private void stubSave() {
        when(applicationRepository.save(any(Application.class))).thenAnswer(invocation -> {
            Application application = invocation.getArgument(0);
            application.setId(1L);
            return application;
        });
    }

    private void stubCardGeneration() {
        VirtualCard card = mock(VirtualCard.class);
        when(card.getId()).thenReturn(10L);
        when(card.getCardTier()).thenReturn(CardTier.PREMIUM);
        when(card.getCreditLimit()).thenReturn(5000);
        when(cardService.generateCard(any(Application.class))).thenReturn(card);
    }

    private ApplicationRequest request(int creditScore, String annualIncome) {
        ApplicationRequest request = new ApplicationRequest();
        request.setApplicantName("Test Applicant");
        request.setEmail("test.applicant@example.com");
        request.setNationalId(NATIONAL_ID);
        request.setAnnualIncome(new BigDecimal(annualIncome));
        request.setCreditScore(creditScore);
        return request;
    }
}