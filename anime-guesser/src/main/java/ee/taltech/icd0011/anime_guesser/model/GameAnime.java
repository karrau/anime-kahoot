package ee.taltech.icd0011.anime_guesser.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Table("game_anime_ids")
public class GameAnime {

    @Column("game_id")
    private Long gameId;

    @Column("anime_id")
    private Long animeId;

    public GameAnime(Long animeId) {
        this.animeId = animeId;
    }
}