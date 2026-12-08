CREATE TABLE game_anime_ids (
                           game_id BIGINT NOT NULL,
                           anime_id BIGINT NOT NULL,
                           CONSTRAINT fk_game_anime_game FOREIGN KEY (game_id) REFERENCES game(id) ON DELETE CASCADE,
                           CONSTRAINT fk_game_anime_anime FOREIGN KEY (anime_id) REFERENCES anime(id),
                           CONSTRAINT uq_game_anime UNIQUE (game_id, anime_id)
);

CREATE INDEX ix_game_anime_game ON game_anime_ids(game_id);
