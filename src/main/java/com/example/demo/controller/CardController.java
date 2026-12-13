package com.example.demo.controller;

import com.example.demo.dto.ActivateCardRequest;
import com.example.demo.service.CardService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/cards")
public class CardController {

    private final CardService cardService;

    public CardController(CardService cardService) {
        this.cardService = cardService;
    }

    @PostMapping("/{cardId}/activate")
    public ResponseEntity<Map<String, String>> activateCard(
            @PathVariable Long cardId,
            @Valid @RequestBody ActivateCardRequest request) {

        cardService.activateCard(cardId, request.getPin());
        return ResponseEntity.ok(Map.of("message", "Card activated successfully"));
    }
}