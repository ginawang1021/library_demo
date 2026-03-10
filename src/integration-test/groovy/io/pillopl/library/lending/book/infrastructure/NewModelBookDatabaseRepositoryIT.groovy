package io.pillopl.library.lending.book.infrastructure

import io.pillopl.library.catalogue.BookId
import io.pillopl.library.catalogue.BookType
import io.pillopl.library.commons.aggregates.Version
import io.pillopl.library.lending.LendingTestContext
import io.pillopl.library.lending.book.new_model.Book
import io.pillopl.library.lending.librarybranch.model.LibraryBranchId
import io.pillopl.library.lending.patron.model.PatronId
import io.vavr.control.Option
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import spock.lang.Specification

import java.time.Instant

import static io.pillopl.library.catalogue.BookType.Circulating
import static io.pillopl.library.lending.book.model.BookFixture.anyBookId
import static io.pillopl.library.lending.librarybranch.model.LibraryBranchFixture.anyBranch
import static io.pillopl.library.lending.patron.model.PatronFixture.anyPatronId

@SpringBootTest(classes = LendingTestContext.class)
class NewModelBookDatabaseRepositoryIT extends Specification {

    @Autowired
    NewModelBookDatabaseRepository newModelBookDatabaseRepository

    def 'should save and retrieve an available book'() {
        given:
            BookId bookId = anyBookId()
            LibraryBranchId branchId = anyBranch()
            Book book = new Book(bookId, Circulating, branchId, Version.zero())
        when:
            newModelBookDatabaseRepository.save(book)
        then:
            Option<Book> loaded = newModelBookDatabaseRepository.findBy(bookId)
            loaded.isDefined()
        and:
            Book found = loaded.get()
            found.bookId == bookId
            found.bookType == Circulating
            found.currentState == "AVAILABLE"
            found.currentBranch == branchId
            found.currentPatron == null
    }

    def 'should save and retrieve an on-hold book'() {
        given:
            BookId bookId = anyBookId()
            LibraryBranchId branchId = anyBranch()
            PatronId patronId = anyPatronId()
            Book book = new Book(bookId, Circulating, branchId, Version.zero())
        when:
            book.placeOnHold(patronId, branchId, null)
            newModelBookDatabaseRepository.save(book)
        then:
            Option<Book> loaded = newModelBookDatabaseRepository.findBy(bookId)
            loaded.isDefined()
        and:
            Book found = loaded.get()
            found.bookId == bookId
            found.bookType == Circulating
            found.currentState == "ON_HOLD"
            found.currentBranch == branchId
            found.currentPatron == patronId
    }

    def 'should save and retrieve a checked-out book'() {
        given:
            BookId bookId = anyBookId()
            LibraryBranchId branchId = anyBranch()
            PatronId patronId = anyPatronId()
            Book book = new Book(bookId, Circulating, branchId, Version.zero())
        when:
            book.placeOnHold(patronId, branchId, null)
            book.checkout(patronId, branchId)
            newModelBookDatabaseRepository.save(book)
        then:
            Option<Book> loaded = newModelBookDatabaseRepository.findBy(bookId)
            loaded.isDefined()
        and:
            Book found = loaded.get()
            found.bookId == bookId
            found.bookType == Circulating
            found.currentState == "CHECKED_OUT"
            found.currentBranch == branchId
            found.currentPatron == patronId
    }

    def 'should handle state transition from available to on-hold'() {
        given:
            BookId bookId = anyBookId()
            LibraryBranchId branchId = anyBranch()
            PatronId patronId = anyPatronId()
            Book book = new Book(bookId, Circulating, branchId, Version.zero())
        and:
            newModelBookDatabaseRepository.save(book)
        when:
            Book loaded = newModelBookDatabaseRepository.findBy(bookId).get()
            loaded.placeOnHold(patronId, branchId, null)
            newModelBookDatabaseRepository.save(loaded)
        then:
            Book reloaded = newModelBookDatabaseRepository.findBy(bookId).get()
            reloaded.currentState == "ON_HOLD"
            reloaded.currentBranch == branchId
            reloaded.currentPatron == patronId
    }

    def 'should handle state transition from on-hold to checked-out'() {
        given:
            BookId bookId = anyBookId()
            LibraryBranchId branchId = anyBranch()
            PatronId patronId = anyPatronId()
            Book book = new Book(bookId, Circulating, branchId, Version.zero())
            book.placeOnHold(patronId, branchId, null)
        and:
            newModelBookDatabaseRepository.save(book)
        when:
            Book loaded = newModelBookDatabaseRepository.findBy(bookId).get()
            loaded.checkout(patronId, branchId)
            newModelBookDatabaseRepository.save(loaded)
        then:
            Book reloaded = newModelBookDatabaseRepository.findBy(bookId).get()
            reloaded.currentState == "CHECKED_OUT"
            reloaded.currentBranch == branchId
            reloaded.currentPatron == patronId
    }

    def 'should handle state transition from checked-out to available via return'() {
        given:
            BookId bookId = anyBookId()
            LibraryBranchId branchId = anyBranch()
            LibraryBranchId returnBranch = anyBranch()
            PatronId patronId = anyPatronId()
            Book book = new Book(bookId, Circulating, branchId, Version.zero())
            book.placeOnHold(patronId, branchId, null)
            book.checkout(patronId, branchId)
        and:
            newModelBookDatabaseRepository.save(book)
        when:
            Book loaded = newModelBookDatabaseRepository.findBy(bookId).get()
            loaded.returnBook(returnBranch)
            newModelBookDatabaseRepository.save(loaded)
        then:
            Book reloaded = newModelBookDatabaseRepository.findBy(bookId).get()
            reloaded.currentState == "AVAILABLE"
            reloaded.currentBranch == returnBranch
            reloaded.currentPatron == null
    }

    def 'should return empty option for non-existent book'() {
        expect:
            newModelBookDatabaseRepository.findBy(anyBookId()).isEmpty()
    }
}
