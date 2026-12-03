package ee.taltech.icd0011.anime_guesser;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AnimeGuesserApplication {

	public static void main(String[] args) {
		SpringApplication.run(AnimeGuesserApplication.class, args);
	}

}
