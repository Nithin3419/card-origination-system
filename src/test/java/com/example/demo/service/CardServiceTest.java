package com.example.demo.service;

import com.example.demo.entity.Application;
import com.example.demo.entity.ApplicationStatus;
import com.example.demo.entity.CardTier;
import com.example.demo.entity.VirtualCard;
import com.example.demo.exception.CardAlreadyActiveException;
import com.example.demo.exception.CardNotFoundException;
import com.example.demo.repository.CardRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CardServiceTest {

    @Mock
    private CardRepository cardRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private CardService cardService;

    @BeforeEach
    void setUp() {
        cardService = new CardService(cardRepository, passwordEncoder);
    }

    // ---------- generateCard ----------

    @Test
    void generateCard_incomeJustBelowThreshold_givesStandardTier() {
        stubSaveReturnsArgument();

        VirtualCard card = cardService.generateCard(approvedApplication("79999"));

        assertEquals(CardTier.STANDARD, card.getCardTier());
        assertEquals(3000, card.getCreditLimit());
    }

    @Test
    void generateCard_incomeExactlyAtThreshold_givesPremiumTier() {
        stubSaveReturnsArgument();

        VirtualCard card = cardService.generateCard(approvedApplication("80000"));

        assertEquals(CardTier.PREMIUM, card.getCardTier());
        assertEquals(10000, card.getCreditLimit());
    }

    @Test
    void generateCard_thresholdWithDifferentScale_usesCompareToNotEquals() {
        stubSaveReturnsArgument();

        VirtualCard card = cardService.generateCard(approvedApplication("80000.00"));

        assertEquals(CardTier.PREMIUM, card.getCardTier());
    }

    @Test
    void generateCard_cardNumberIsSixteenDigits() {
        stubSaveReturnsArgument();

        for (int i = 0; i < 50; i++) {
            VirtualCard card = cardService.generateCard(approvedApplication("50000"));
            assertTrue(card.getCardNumber().matches("\\d{16}"),
                    "Card number must be 16 digits but was " + card.getCardNumber());
        }
    }

    @Test
    void generateCard_cvvIsThreeDigits() {
        stubSaveReturnsArgument();

        for (int i = 0; i < 50; i++) {
            VirtualCard card = cardService.generateCard(approvedApplication("50000"));
            assertTrue(card.getCvv().matches("\\d{3}"),
                    "CVV must be 3 digits but was " + card.getCvv());
        }
    }

    @Test
    void generateCard_newCardIsInactiveWithoutPinAndExpiresInFourYears() {
        stubSaveReturnsArgument();
        Application app = approvedApplication("50000");

        VirtualCard card = cardService.generateCard(app);

        assertFalse(card.isActive());
        assertNull(card.getPinHash());
        assertEquals(LocalDate.now().plusYears(4), card.getExpiryDate());
        assertEquals(app, card.getApplication());
    }

    @Test
    void generateCard_retriesWhenCardNumberAlreadyExists() {
        stubSaveReturnsArgument();
        when(cardRepository.existsByCardNumber(any())).thenReturn(true, false);

        VirtualCard card = cardService.generateCard(approvedApplication("50000"));

        verify(cardRepository, times(2)).existsByCardNumber(any());
        verify(cardRepository).save(card);
    }

    @Test
    void generateCard_applicationNotApproved_throwsAndSavesNothing() {
        Application pending = approvedApplication("90000");
        pending.setStatus(ApplicationStatus.PENDING);

        assertThrows(IllegalStateException.class, () -> cardService.generateCard(pending));

        verify(cardRepository, never()).save(any());
    }

    // ---------- activateCard ----------

    @Test
    void activateCard_success_storesBcryptHashAndActivates() {
        VirtualCard card = inactiveCard();
        when(cardRepository.findById(1L)).thenReturn(Optional.of(card));

        cardService.activateCard(1L, "1234");

        assertTrue(card.isActive());
        assertTrue(card.getPinHash().startsWith("$2"), "PIN must be stored as a BCrypt hash");
        assertNotEquals("1234", card.getPinHash());
        assertTrue(passwordEncoder.matches("1234", card.getPinHash()));
        verify(cardRepository).save(card);
    }

    @Test
    void activateCard_pinWithLeadingZero_isHashedCorrectly() {
        VirtualCard card = inactiveCard();
        when(cardRepository.findById(1L)).thenReturn(Optional.of(card));

        cardService.activateCard(1L, "0123");

        assertTrue(passwordEncoder.matches("0123", card.getPinHash()));
    }

    @Test
    void activateCard_cardNotFound_throwsCardNotFoundException() {
        when(cardRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(CardNotFoundException.class, () -> cardService.activateCard(99L, "1234"));

        verify(cardRepository, never()).save(any());
    }

    @Test
    void activateCard_alreadyActive_throwsCardAlreadyActiveException() {
        VirtualCard card = inactiveCard();
        card.setActive(true);
        when(cardRepository.findById(1L)).thenReturn(Optional.of(card));

        assertThrows(CardAlreadyActiveException.class, () -> cardService.activateCard(1L, "1234"));

        assertNull(card.getPinHash());
        verify(cardRepository, never()).save(any());
    }

    // ---------- helpers ----------

    private void stubSaveReturnsArgument() {
        when(cardRepository.save(any(VirtualCard.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Application approvedApplication(String annualIncome) {
        Application app = new Application();
        app.setStatus(ApplicationStatus.APPROVED);
        app.setAnnualIncome(new BigDecimal(annualIncome));
        return app;
    }

    private VirtualCard inactiveCard() {
        VirtualCard card = new VirtualCard();
        card.setId(1L);
        card.setActive(false);
        return card;
    }
}