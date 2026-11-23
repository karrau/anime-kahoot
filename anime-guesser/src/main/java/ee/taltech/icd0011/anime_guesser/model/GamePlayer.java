package ee.taltech.icd0011.anime_guesser.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Table("game_player")
public class GamePlayer {
    @Id
    private Long id;

    @Column("game_id")
    private Long gameId;

    @Column("user_id")
    private Long userId;

    private Integer score;

    @Column("joined_at")
    private LocalDateTime joinedAt;
}
