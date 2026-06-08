package com.example.bai2.service;

import com.example.bai2.dto.ArtworkDto;
import com.example.bai2.model.Account;
import com.example.bai2.model.Artwork;
import com.example.bai2.repository.AccountRepository;
import com.example.bai2.repository.ArtworkRepository;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class ArtworkService {

    private static final String ROLE_ADMIN = "ROLE_ADMIN";
    private static final String ROLE_ARTIST = "ROLE_ARTIST";

    private final ArtworkRepository artworkRepository;
    private final AccountRepository accountRepository;

    public ArtworkService(ArtworkRepository artworkRepository, AccountRepository accountRepository) {
        this.artworkRepository = artworkRepository;
        this.accountRepository = accountRepository;
    }

    @Transactional(readOnly = true)
    public List<ArtworkDto> findVisibleArtworksForCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Account account = accountRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("Current account not found"));

        Set<String> authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toUnmodifiableSet());

        boolean admin = authorities.contains(ROLE_ADMIN);
        boolean artist = authorities.contains(ROLE_ARTIST);

        log.debug("Fetching artworks for user: {} (admin={}, artist={})", 
                authentication.getName(), admin, artist);

        List<ArtworkDto> artworks = artworkRepository.findAll().stream()
                .filter(artwork -> admin || canArtistView(artwork, account, artist))
                .map(this::toDto)
                .toList();

        log.info("User {} can see {} artwork(s)", authentication.getName(), artworks.size());
        return artworks;
    }

    private boolean canArtistView(Artwork artwork, Account account, boolean artist) {
        return artist && (artwork.isPublished() || artwork.getOwner().getId().equals(account.getId()));
    }

    private ArtworkDto toDto(Artwork artwork) {
        return new ArtworkDto(
                artwork.getId(),
                artwork.getTitle(),
                artwork.getDescription(),
                artwork.isPublished(),
                artwork.getOwner().getId(),
                artwork.getOwner().getUsername()
        );
    }
}
