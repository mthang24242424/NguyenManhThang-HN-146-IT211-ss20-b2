package com.example.bai2.config;

import com.example.bai2.model.Account;
import com.example.bai2.model.Artwork;
import com.example.bai2.model.Role;
import com.example.bai2.repository.AccountRepository;
import com.example.bai2.repository.ArtworkRepository;
import com.example.bai2.repository.RoleRepository;
import java.util.List;
import java.util.Set;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataInitializer implements ApplicationRunner {

    private final RoleRepository roleRepository;
    private final AccountRepository accountRepository;
    private final ArtworkRepository artworkRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(
            RoleRepository roleRepository,
            AccountRepository accountRepository,
            ArtworkRepository artworkRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.roleRepository = roleRepository;
        this.accountRepository = accountRepository;
        this.artworkRepository = artworkRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments applicationArguments) {
        Role adminRole = roleRepository.findByRoleName("ROLE_ADMIN")
                .orElseGet(() -> roleRepository.save(Role.builder().roleName("ROLE_ADMIN").build()));
        Role artistRole = roleRepository.findByRoleName("ROLE_ARTIST")
                .orElseGet(() -> roleRepository.save(Role.builder().roleName("ROLE_ARTIST").build()));

        Account admin = accountRepository.findByUsername("admin")
                .orElseGet(() -> accountRepository.save(Account.builder()
                        .username("admin")
                        .password(passwordEncoder.encode("admin123"))
                        .active(true)
                        .roles(Set.of(adminRole))
                        .build()));
        Account artistOne = accountRepository.findByUsername("artist1")
                .orElseGet(() -> accountRepository.save(Account.builder()
                        .username("artist1")
                        .password(passwordEncoder.encode("artist123"))
                        .active(true)
                        .roles(Set.of(artistRole))
                        .build()));
        Account artistTwo = accountRepository.findByUsername("artist2")
                .orElseGet(() -> accountRepository.save(Account.builder()
                        .username("artist2")
                        .password(passwordEncoder.encode("artist123"))
                        .active(true)
                        .roles(Set.of(artistRole))
                        .build()));

        if (artworkRepository.count() == 0) {
            artworkRepository.saveAll(List.of(
                    Artwork.builder()
                            .title("Public Landscape")
                            .description("Published artwork owned by artist1")
                            .published(true)
                            .owner(artistOne)
                            .build(),
                    Artwork.builder()
                            .title("Private Sketch")
                            .description("Unpublished artwork owned by artist1")
                            .published(false)
                            .owner(artistOne)
                            .build(),
                    Artwork.builder()
                            .title("Public Portrait")
                            .description("Published artwork owned by artist2")
                            .published(true)
                            .owner(artistTwo)
                            .build(),
                    Artwork.builder()
                            .title("Hidden Sculpture")
                            .description("Unpublished artwork owned by artist2")
                            .published(false)
                            .owner(artistTwo)
                            .build(),
                    Artwork.builder()
                            .title("Curator Draft")
                            .description("Unpublished artwork owned by admin")
                            .published(false)
                            .owner(admin)
                            .build()
            ));
        }
    }
}
