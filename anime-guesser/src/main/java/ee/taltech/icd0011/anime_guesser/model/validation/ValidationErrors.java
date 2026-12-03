package ee.taltech.icd0011.anime_guesser.model.validation;

import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

@Getter
public class ValidationErrors {
    private List<ValidationError> errors = new ArrayList<>();
}
