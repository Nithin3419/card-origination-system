package com.example.demo.service;

import com.example.demo.entity.Application;
import com.example.demo.entity.ApplicationStatus;
import com.example.demo.entity.CardTier;
import com.example.demo.entity.VirtualCard;
import com.example.demo.exception.CardAlreadyActiveException;
import com.example.demo.exception.CardNotFoundException;
import com.example.demo.repository.CardRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;

@Service
public class CardService {

    private static final BigDecimal PREMIUM_INCOME_THRESHOLD = new BigDecimal("80000");
    private static final int PREMIUM_CREDIT_LIMIT = 10000;
    private static final int STANDARD_CREDIT_LIMIT = 3000;
    private static final int CARD_NUMBER_LENGTH = 16;
    private static final int CVV_LENGTH = 3;
    private static final int CARD_VALIDITY_YEARS = 4;
    private static final int MAX_CARD_NUMBER_ATTEMPTS = 20;

    private final CardRepository cardRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();

    public CardService(CardRepository cardRepository, PasswordEncoder passwordEncoder) {
        this.cardRepository = cardRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Creates and saves an inactive virtual card for an APPROVED application.
     * Signature is part of the team contract (called by the application module).
     */
    @Transactional
    public VirtualCard generateCard(Application app) {
        if (app == null) {
            throw new IllegalArgumentException("Application must not be null");
        }
        if (app.getStatus() != ApplicationStatus.APPROVED) {
            throw new IllegalStateException("Cards can only be generated for APPROVED applications");
        }

        boolean premium = app.getAnnualIncome() != null
                && app.getAnnualIncome().compareTo(PREMIUM_INCOME_THRESHOLD) >= 0;

        VirtualCard card = new VirtualCard();
        card.setApplication(app);
        card.setCardTier(premium ? CardTier.PREMIUM : CardTier.STANDARD);
        card.setCreditLimit(premium ? PREMIUM_CREDIT_LIMIT : STANDARD_CREDIT_LIMIT);
        card.setCardNumber(generateUniqueCardNumber());
        card.setCvv(randomDigits(CVV_LENGTH));
        card.setExpiryDate(LocalDate.now().plusYears(CARD_VALIDITY_YEARS));
        card.setActive(false);
        card.setPinHash(null);

        return cardRepository.save(card);
    }

    /**
     * Activates a card by hashing the PIN with BCrypt. The plain PIN is never stored.
     */
    @Transactional
    public void activateCard(Long cardId, String pin) {
        VirtualCard card = cardRepository.findById(cardId)
                .orElseThrow(() -> new CardNotFoundException("Card not found with id: " + cardId));

        if (card.isActive()) {
            throw new CardAlreadyActiveException("Card is already active");
        }

        card.setPinHash(passwordEncoder.encode(pin));
        card.setActive(true);
        cardRepository.save(card);
    }

    private String generateUniqueCardNumber() {
        for (int attempt = 0; attempt < MAX_CARD_NUMBER_ATTEMPTS; attempt++) {
            String candidate = randomDigits(CARD_NUMBER_LENGTH);
            if (!cardRepository.existsByCardNumber(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique card number");
    }

    // Built digit by digit so leading zeros are kept (values stay Strings).
    private String randomDigits(int length) {
        StringBuilder digits = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            digits.append(secureRandom.nextInt(10));
        }
        return digits.toString();
    }
}