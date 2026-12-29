package ee.taltech.icd0011.anime_guesser.repository;


import ee.taltech.icd0011.anime_guesser.model.Anime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;


@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
class AnimeRepositoryTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private AnimeRepository animeRepository;

    @Test
    void findByIdIn_returnsOnlyAnimeExistingInTheDatabase() {
        Anime first = animeRepository.save(new Anime(null, "Naruto"));
        Anime second = animeRepository.save(new Anime(null, "One Piece"));

        List<Anime> result = animeRepository.findByIdIn(
                List.of(first.getId(), second.getId(), 999L)
        );

        assertThat(result)
                .extracting(Anime::getId)
                .containsExactlyInAnyOrder(first.getId(), second.getId());
    }
}
