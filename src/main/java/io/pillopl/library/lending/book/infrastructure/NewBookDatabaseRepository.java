package io.pillopl.library.lending.book.infrastructure;

import io.pillopl.library.catalogue.BookId;
import io.pillopl.library.commons.aggregates.AggregateRootIsStale;
import io.pillopl.library.lending.book.new_model.Book;
import io.pillopl.library.lending.book.new_model.BookRepository;
import io.vavr.control.Option;
import io.vavr.control.Try;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

import static io.pillopl.library.lending.book.infrastructure.NewBookDatabaseEntity.BookState.*;
import static io.vavr.control.Option.none;
import static io.vavr.control.Option.of;

@AllArgsConstructor(access = AccessLevel.PACKAGE)
public class NewBookDatabaseRepository implements BookRepository {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public Option<Book> findBy(BookId bookId) {
        return findBookById(bookId)
                .map(NewBookDatabaseEntity::toDomainModel);
    }

    private Option<NewBookDatabaseEntity> findBookById(BookId bookId) {
        return Try
                .ofSupplier(() -> of(jdbcTemplate.queryForObject(
                        "SELECT b.* FROM book_database_entity b WHERE b.book_id = ?",
                        new BeanPropertyRowMapper<>(NewBookDatabaseEntity.class),
                        bookId.getBookId())))
                .getOrElse(none());
    }

    @Override
    public void save(Book book) {
        findBy(book.getBookId())
                .map(entity -> updateOptimistically(book))
                .onEmpty(() -> insertNew(book));
    }

    private int updateOptimistically(Book book) {
        int result;
        String state = book.getCurrentState();
        if ("AVAILABLE".equals(state)) {
            result = updateAvailable(book);
        } else if ("ON_HOLD".equals(state)) {
            result = updateOnHold(book);
        } else if ("CHECKED_OUT".equals(state)) {
            result = updateCheckedOut(book);
        } else {
            throw new IllegalArgumentException("Unknown state: " + state);
        }
        if (result == 0) {
            throw new AggregateRootIsStale("Someone has updated book in the meantime, book: " + book);
        }
        return result;
    }

    private int updateAvailable(Book book) {
        return jdbcTemplate.update(
                "UPDATE book_database_entity b SET b.book_state = ?, b.available_at_branch = ?, " +
                        "b.on_hold_at_branch = NULL, b.on_hold_by_patron = NULL, b.on_hold_till = NULL, " +
                        "b.checked_out_at_branch = NULL, b.checked_out_by_patron = NULL, " +
                        "b.version = ? WHERE book_id = ? AND version = ?",
                Available.toString(),
                book.getCurrentBranch().getLibraryBranchId(),
                book.getVersion().getVersion() + 1,
                book.getBookId().getBookId(),
                book.getVersion().getVersion());
    }

    private int updateOnHold(Book book) {
        return jdbcTemplate.update(
                "UPDATE book_database_entity b SET b.book_state = ?, b.on_hold_at_branch = ?, " +
                        "b.on_hold_by_patron = ?, b.on_hold_till = ?, " +
                        "b.available_at_branch = NULL, b.checked_out_at_branch = NULL, b.checked_out_by_patron = NULL, " +
                        "b.version = ? WHERE book_id = ? AND version = ?",
                OnHold.toString(),
                book.getCurrentBranch().getLibraryBranchId(),
                book.getCurrentPatron().getPatronId(),
                getHoldTill(book),
                book.getVersion().getVersion() + 1,
                book.getBookId().getBookId(),
                book.getVersion().getVersion());
    }

    private int updateCheckedOut(Book book) {
        return jdbcTemplate.update(
                "UPDATE book_database_entity b SET b.book_state = ?, b.checked_out_at_branch = ?, " +
                        "b.checked_out_by_patron = ?, " +
                        "b.available_at_branch = NULL, b.on_hold_at_branch = NULL, b.on_hold_by_patron = NULL, b.on_hold_till = NULL, " +
                        "b.version = ? WHERE book_id = ? AND version = ?",
                CheckedOut.toString(),
                book.getCurrentBranch().getLibraryBranchId(),
                book.getCurrentPatron().getPatronId(),
                book.getVersion().getVersion() + 1,
                book.getBookId().getBookId(),
                book.getVersion().getVersion());
    }

    private Instant getHoldTill(Book book) {
        if (book.getState() instanceof io.pillopl.library.lending.book.new_model.OnHoldState) {
            io.pillopl.library.lending.book.new_model.OnHoldState onHoldState = 
                    (io.pillopl.library.lending.book.new_model.OnHoldState) book.getState();
            return onHoldState.getHoldTill();
        }
        return null;
    }

    private void insertNew(Book book) {
        String state = book.getCurrentState();
        if ("AVAILABLE".equals(state)) {
            insertAvailable(book);
        } else if ("ON_HOLD".equals(state)) {
            insertOnHold(book);
        } else if ("CHECKED_OUT".equals(state)) {
            insertCheckedOut(book);
        } else {
            throw new IllegalArgumentException("Unknown state: " + state);
        }
    }

    private int insertAvailable(Book book) {
        return insert(
                book.getBookId().getBookId(),
                book.getBookType().toString(),
                Available,
                book.getCurrentBranch().getLibraryBranchId(),
                null, null, null, null, null);
    }

    private int insertOnHold(Book book) {
        return insert(
                book.getBookId().getBookId(),
                book.getBookType().toString(),
                OnHold,
                null,
                book.getCurrentBranch().getLibraryBranchId(),
                book.getCurrentPatron().getPatronId(),
                getHoldTill(book),
                null, null);
    }

    private int insertCheckedOut(Book book) {
        return insert(
                book.getBookId().getBookId(),
                book.getBookType().toString(),
                CheckedOut,
                null, null, null, null,
                book.getCurrentBranch().getLibraryBranchId(),
                book.getCurrentPatron().getPatronId());
    }

    private int insert(UUID bookId, String bookType, NewBookDatabaseEntity.BookState state,
                       UUID availableAt, UUID onHoldAt, UUID onHoldBy, Instant onHoldTill,
                       UUID checkedOutAt, UUID checkedOutBy) {
        return jdbcTemplate.update(
                "INSERT INTO book_database_entity " +
                        "(id, book_id, book_type, book_state, available_at_branch, " +
                        "on_hold_at_branch, on_hold_by_patron, on_hold_till, " +
                        "checked_out_at_branch, checked_out_by_patron, version) VALUES " +
                        "(book_database_entity_seq.nextval, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)",
                bookId, bookType, state.toString(), availableAt, onHoldAt, onHoldBy, onHoldTill, checkedOutAt, checkedOutBy);
    }
}
