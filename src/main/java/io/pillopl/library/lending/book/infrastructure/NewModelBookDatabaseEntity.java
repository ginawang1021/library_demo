package io.pillopl.library.lending.book.infrastructure;

import io.pillopl.library.catalogue.BookId;
import io.pillopl.library.catalogue.BookType;
import io.pillopl.library.commons.aggregates.Version;
import io.pillopl.library.lending.book.new_model.*;
import io.pillopl.library.lending.librarybranch.model.LibraryBranchId;
import io.pillopl.library.lending.patron.model.PatronId;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@NoArgsConstructor
@Data
class NewModelBookDatabaseEntity {

    private static final String STATE_AVAILABLE = "AVAILABLE";
    private static final String STATE_ON_HOLD = "ON_HOLD";
    private static final String STATE_CHECKED_OUT = "CHECKED_OUT";

    UUID book_id;
    BookType book_type;
    String book_state;
    UUID available_at_branch;
    UUID on_hold_at_branch;
    UUID on_hold_by_patron;
    UUID checked_out_at_branch;
    UUID checked_out_by_patron;
    int version;

    Book toDomainModel() {
        BookId bookId = new BookId(book_id);
        Version ver = new Version(version);

        switch (book_state) {
            case STATE_AVAILABLE:
                return toAvailableBook(bookId, ver);
            case STATE_ON_HOLD:
                return toOnHoldBook(bookId, ver);
            case STATE_CHECKED_OUT:
                return toCheckedOutBook(bookId, ver);
            default:
                throw new IllegalStateException("Unknown book state: " + book_state);
        }
    }

    private Book toAvailableBook(BookId bookId, Version ver) {
        return new Book(bookId, book_type, new LibraryBranchId(available_at_branch), ver);
    }

    private Book toOnHoldBook(BookId bookId, Version ver) {
        // Create a temporary book so the state can hold a back-reference
        Book tempBook = new Book(bookId, book_type, new LibraryBranchId(on_hold_at_branch), ver);
        OnHoldState onHoldState = new OnHoldState(tempBook,
                new LibraryBranchId(on_hold_at_branch),
                new PatronId(on_hold_by_patron),
                null);
        return Book.reconstitute(bookId, book_type, onHoldState, ver);
    }

    private Book toCheckedOutBook(BookId bookId, Version ver) {
        // Create a temporary book so the state can hold a back-reference
        Book tempBook = new Book(bookId, book_type, new LibraryBranchId(checked_out_at_branch), ver);
        CheckedOutState checkedOutState = new CheckedOutState(tempBook,
                new LibraryBranchId(checked_out_at_branch),
                new PatronId(checked_out_by_patron));
        return Book.reconstitute(bookId, book_type, checkedOutState, ver);
    }

    static NewModelBookDatabaseEntity fromDomainModel(Book book) {
        NewModelBookDatabaseEntity entity = new NewModelBookDatabaseEntity();
        entity.book_id = book.getBookId().getBookId();
        entity.book_type = book.getBookType();
        entity.book_state = book.getState().getStateName();
        entity.version = book.getVersion().getVersion();

        BookState state = book.getState();
        LibraryBranchId branch = state.getCurrentBranch();
        PatronId patron = state.getCurrentPatron();

        switch (entity.book_state) {
            case STATE_AVAILABLE:
                entity.available_at_branch = branch != null ? branch.getLibraryBranchId() : null;
                break;
            case STATE_ON_HOLD:
                entity.on_hold_at_branch = branch != null ? branch.getLibraryBranchId() : null;
                entity.on_hold_by_patron = patron != null ? patron.getPatronId() : null;
                break;
            case STATE_CHECKED_OUT:
                entity.checked_out_at_branch = branch != null ? branch.getLibraryBranchId() : null;
                entity.checked_out_by_patron = patron != null ? patron.getPatronId() : null;
                break;
            default:
                throw new IllegalStateException("Unknown book state: " + entity.book_state);
        }

        return entity;
    }
}
