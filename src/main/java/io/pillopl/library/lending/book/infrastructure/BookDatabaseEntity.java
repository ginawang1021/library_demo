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

import static io.pillopl.library.lending.book.infrastructure.BookDatabaseEntity.BookState.*;
import static io.vavr.API.*;

@NoArgsConstructor
@Data
class BookDatabaseEntity {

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
        Book book = new Book(new BookId(book_id), book_type, getBranchForState(), new Version(version));
        return Match(book_state).of(
                Case($(Available), () -> book),
                Case($(OnHold), () -> {
                    book.placeOnHold(new PatronId(on_hold_by_patron), new LibraryBranchId(on_hold_at_branch), on_hold_till);
                    return book;
                }),
                Case($(CheckedOut), () -> {
                    book.placeOnHold(new PatronId(checked_out_by_patron), new LibraryBranchId(checked_out_at_branch), null);
                    book.checkout(new PatronId(checked_out_by_patron), new LibraryBranchId(checked_out_at_branch));
                    return book;
                })
        );
    }

    private LibraryBranchId getBranchForState() {
        return Match(book_state).of(
                Case($(Available), () -> new LibraryBranchId(available_at_branch)),
                Case($(OnHold), () -> new LibraryBranchId(on_hold_at_branch)),
                Case($(CheckedOut), () -> new LibraryBranchId(checked_out_at_branch))
        );
    }
}

