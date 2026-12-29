ALTER TABLE game
    DROP COLUMN created_at,
    DROP COLUMN finished_at;

ALTER TABLE game_player
    DROP COLUMN joined_at;

ALTER TABLE round
    DROP COLUMN ended_at;

ALTER TABLE round_answer
    DROP COLUMN answer_text,
    DROP COLUMN submitted_at;
