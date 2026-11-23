package ee.taltech.icd0011.anime_guesser.model;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;



@Data
@NoArgsConstructor
@AllArgsConstructor
@Table("anime")
public class Anime {

    @Id
    private Long id;

    @Column("anime_name")
    private String animeName;

}
