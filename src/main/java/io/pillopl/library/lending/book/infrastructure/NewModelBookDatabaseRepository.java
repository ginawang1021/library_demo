package io.pillopl.library.lending.book.infrastructure;

import io.pillopl.library.catalogue.BookId;
import io.pillopl.library.commons.aggregates.AggregateRootIsStale;
import io.pillopl.library.lending.book.new_model.Book;
import io.pillopl.library.lending.book.new_model.BookRepository;
import io.pillopl.library.lending.book.new_model.BookState;
import io.vavr.control.Option;
import io.vavr.control.Try;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;

import static io.vavr.control.Option.none;
import static io.vavr.control.Option.of;

class NewModelBookDatabaseRepository implements BookRepository {

    private final JdbcTemplate jdbcTemplate;

    NewModelBookDatabaseRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Option<Book> findBy(BookId bookId) {
        return findEntityById(bookId)
                .map(NewModelBookDatabaseEntity::toDomainModel);
    }

    private Option<NewModelBookDatabaseEntity> findEntityById(BookId bookId) {
        return Try
                .ofSupplier(() -> of(jdbcTemplate.queryForObject(
                        "SELECT b.* FROM book_database_entity b WHERE b.book_id = ?",
                        new BeanPropertyRowMapper<>(NewModelBookDatabaseEntity.class),
                        bookId.getBookId())))
                .getOrElse(none());
    }

    @Override
    public void save(Book book) {
        findEntityById(book.getBookId())
                .map(existing -> updateOptimistically(book))
                .onEmpty(() -> insertNew(book));
    }

    private int updateOptimistically(Book book) {
        NewModelBookDatabaseEntity entity = NewModelBookDatabaseEntity.fromDomainModel(book);
        String stateName = book.getState().getStateName();
        // In the new model, Book increments version during state transitions.
        // The entity version is the current (new) version; the DB still has version - 1.
        int currentVersion = entity.getVersion();
        int previousVersion = currentVersion - 1;

        int result;
        switch (stateName) {
            case "AVAILABLE":
                result = jdbcTemplate.update(
                        "UPDATE book_database_entity b SET b.book_state = ?, b.available_at_branch = ?, b.version = ? WHERE book_id = ? AND version = ?",
                        entity.getBook_state(),
                        entity.getAvailable_at_branch(),
                        currentVersion,
                        entity.getBook_id(),
                        previousVersion);
                break;
            case "ON_HOLD":
                result = jdbcTemplate.update(
                        "UPDATE book_database_entity b SET b.book_state = ?, b.on_hold_at_branch = ?, b.on_hold_by_patron = ?, b.on_hold_till = ?, b.version = ? WHERE book_id = ? AND version = ?",
                        entity.getBook_state(),
                        entity.getOn_hold_at_branch(),
                        entity.getOn_hold_by_patron(),
                        null,
                        currentVersion,
                        entity.getBook_id(),
                        previousVersion);
                break;
            case "CHECKED_OUT":
                result = jdbcTemplate.update(
                        "UPDATE book_database_entity b SET b.book_state = ?, b.checked_out_at_branch = ?, b.checked_out_by_patron = ?, b.version = ? WHERE book_id = ? AND version = ?",
                        entity.getBook_state(),
                        entity.getChecked_out_at_branch(),
                        entity.getChecked_out_by_patron(),
                        currentVersion,
                        entity.getBook_id(),
                        previousVersion);
                break;
            default:
                throw new IllegalStateException("Unknown book state: " + stateName);
        }

        if (result == 0) {
            throw new AggregateRootIsStale("Someone has updated book in the meantime, book: " + book);
        }
        return result;
    }

    private void insertNew(Book book) {
        NewModelBookDatabaseEntity entity = NewModelBookDatabaseEntity.fromDomainModel(book);
        jdbcTemplate.update("INSERT INTO book_database_entity " +
                        "(id, " +
                        "book_id, " +
                        "book_type, " +
                        "book_state, " +
                        "available_at_branch," +
                        "on_hold_at_branch, " +
                        "on_hold_by_patron, " +
                        "on_hold_till, " +
                        "checked_out_at_branch, " +
                        "checked_out_by_patron, " +
                        "version) VALUES " +
                        "(book_database_entity_seq.nextval, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                entity.getBook_id(),
                entity.getBook_type().toString(),
                entity.getBook_state(),
                entity.getAvailable_at_branch(),
                entity.getOn_hold_at_branch(),
                entity.getOn_hold_by_patron(),
                null,
                entity.getChecked_out_at_branch(),
                entity.getChecked_out_by_patron(),
                entity.getVersion());
    }
}
