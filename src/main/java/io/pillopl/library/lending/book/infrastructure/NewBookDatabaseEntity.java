package io.pillopl.library.lending.book.infrastructure;

import io.pillopl.library.catalogue.BookId;
import io.pillopl.library.catalogue.BookType;
import io.pillopl.library.commons.aggregates.Version;
import io.pillopl.library.lending.book.new_model.Book;
import io.pillopl.library.lending.librarybranch.model.LibraryBranchId;
import io.pillopl.library.lending.patron.model.PatronId;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@NoArgsConstructor
@Data
class NewBookDatabaseEntity {

    enum BookState {
        Available, OnHold, CheckedOut
    }

    UUID book_id;
    BookType book_type;
    BookState book_state;
    UUID available_at_branch;
    UUID on_hold_at_branch;
    UUID on_hold_by_patron;
    Instant on_hold_till;
    UUID checked_out_at_branch;
    UUID checked_out_by_patron;
    int version;

    Book toDomainModel() {
        String stateName = mapStateToName(book_state);
        LibraryBranchId branch = determineBranch();
        PatronId patronId = determinePatron();
        
        return Book.reconstitute(
                new BookId(book_id),
                book_type,
                stateName,
                branch,
                patronId,
                on_hold_till,
                new Version(version)
        );
    }

    private String mapStateToName(BookState state) {
        if (state == Available) {
            return "AVAILABLE";
        } else if (state == OnHold) {
            return "ON_HOLD";
        } else if (state == CheckedOut) {
            return "CHECKED_OUT";
        }
        throw new IllegalArgumentException("Unknown state: " + state);
    }

    private LibraryBranchId determineBranch() {
        if (available_at_branch != null) {
            return new LibraryBranchId(available_at_branch);
        } else if (on_hold_at_branch != null) {
            return new LibraryBranchId(on_hold_at_branch);
        } else if (checked_out_at_branch != null) {
            return new LibraryBranchId(checked_out_at_branch);
        }
        return null;
    }

    private PatronId determinePatron() {
        if (on_hold_by_patron != null) {
            return new PatronId(on_hold_by_patron);
        } else if (checked_out_by_patron != null) {
            return new PatronId(checked_out_by_patron);
        }
        return null;
    }
}
