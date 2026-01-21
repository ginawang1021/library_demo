package io.pillopl.library.lending.book.application;

import io.pillopl.library.catalogue.BookId;
import io.pillopl.library.commons.events.DomainEvents;
import io.pillopl.library.lending.book.new_model.Book;
import io.pillopl.library.lending.book.new_model.BookDuplicateHoldFound;
import io.pillopl.library.lending.book.new_model.BookRepository;
import io.pillopl.library.lending.librarybranch.model.LibraryBranchId;
import io.pillopl.library.lending.patron.model.PatronEvent.*;
import io.pillopl.library.lending.patron.model.PatronId;
import lombok.AllArgsConstructor;
import org.springframework.context.event.EventListener;

import java.time.Instant;

@AllArgsConstructor
public class PatronEventsHandler {

    private final BookRepository bookRepository;
    private final DomainEvents domainEvents;

    @EventListener
    void handle(BookPlacedOnHold bookPlacedOnHold) {
        bookRepository.findBy(new BookId(bookPlacedOnHold.getBookId()))
                .peek(book -> handleBookPlacedOnHold(book, bookPlacedOnHold))
                .peek(this::saveBook);
    }

    @EventListener
    void handle(BookCheckedOut bookCheckedOut) {
        bookRepository.findBy(new BookId(bookCheckedOut.getBookId()))
                .peek(book -> handleBookCheckedOut(book, bookCheckedOut))
                .peek(this::saveBook);
    }

    @EventListener
    void handle(BookHoldExpired holdExpired) {
        bookRepository.findBy(new BookId(holdExpired.getBookId()))
                .peek(book -> handleBookHoldExpired(book, holdExpired))
                .peek(this::saveBook);
    }

    @EventListener
    void handle(BookHoldCanceled holdCanceled) {
        bookRepository.findBy(new BookId(holdCanceled.getBookId()))
                .peek(book -> handleBookHoldCanceled(book, holdCanceled))
                .peek(this::saveBook);
    }

    @EventListener
    void handle(BookReturned bookReturned) {
        bookRepository.findBy(new BookId(bookReturned.getBookId()))
                .peek(book -> handleBookReturned(book, bookReturned))
                .peek(this::saveBook);
    }

    private void handleBookPlacedOnHold(Book book, BookPlacedOnHold bookPlacedOnHold) {
        String currentState = book.getCurrentState();
        if ("AVAILABLE".equals(currentState)) {
            book.placeOnHold(
                    new PatronId(bookPlacedOnHold.getPatronId()),
                    new LibraryBranchId(bookPlacedOnHold.getLibraryBranchId()),
                    bookPlacedOnHold.getHoldTill());
        } else if ("ON_HOLD".equals(currentState)) {
            raiseDuplicateHoldFoundEvent(book, bookPlacedOnHold);
        }
    }

    private void raiseDuplicateHoldFoundEvent(Book book, BookPlacedOnHold bookPlacedOnHold) {
        PatronId currentPatron = book.getCurrentPatron();
        if (currentPatron != null && currentPatron.equals(new PatronId(bookPlacedOnHold.getPatronId()))) {
            return;
        }
        domainEvents.publish(
                new BookDuplicateHoldFound(
                        Instant.now(),
                        currentPatron != null ? currentPatron.getPatronId() : null,
                        bookPlacedOnHold.getPatronId(),
                        bookPlacedOnHold.getLibraryBranchId(),
                        bookPlacedOnHold.getBookId()));
    }

    private void handleBookHoldExpired(Book book, BookHoldExpired holdExpired) {
        if ("ON_HOLD".equals(book.getCurrentState())) {
            book.expireHold();
        }
    }

    private void handleBookHoldCanceled(Book book, BookHoldCanceled holdCanceled) {
        if ("ON_HOLD".equals(book.getCurrentState())) {
            book.cancelHold();
        }
    }

    private void handleBookCheckedOut(Book book, BookCheckedOut bookCheckedOut) {
        if ("ON_HOLD".equals(book.getCurrentState())) {
            book.checkout(
                    new PatronId(bookCheckedOut.getPatronId()),
                    new LibraryBranchId(bookCheckedOut.getLibraryBranchId()));
        }
    }

    private void handleBookReturned(Book book, BookReturned bookReturned) {
        if ("CHECKED_OUT".equals(book.getCurrentState())) {
            book.returnBook(new LibraryBranchId(bookReturned.getLibraryBranchId()));
        }
    }

    private void saveBook(Book book) {
        bookRepository.save(book);
    }

}
