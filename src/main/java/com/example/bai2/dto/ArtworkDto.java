package com.example.bai2.dto;

public record ArtworkDto(
        Long id,
        String title,
        String description,
        boolean published,
        Long ownerId,
        String ownerUsername
) {
}
