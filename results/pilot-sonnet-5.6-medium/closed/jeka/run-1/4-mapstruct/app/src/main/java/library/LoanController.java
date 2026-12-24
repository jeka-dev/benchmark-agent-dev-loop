package library;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class LoanController {

    record NewLoan(@NotBlank @Size(max = 255) String borrower) {
    }

    private final LibraryService library;
    private final LoanMapper mapper;

    LoanController(LibraryService library, LoanMapper mapper) {
        this.library = library;
        this.mapper = mapper;
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    LoanResponse borrow(@PathVariable long id, @Valid @RequestBody NewLoan request) {
        return mapper.toResponse(library.borrow(id, request.borrower()));
    }

    @PostMapping("/loans/{id}/return")
    LoanResponse giveBack(@PathVariable long id) {
        return mapper.toResponse(library.returnLoan(id));
    }
}
