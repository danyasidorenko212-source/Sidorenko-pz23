package com.ua.amazonua.service;

import com.ua.amazonua.domain.Book;
import com.ua.amazonua.exception.BookNotFoundException;
import com.ua.amazonua.repository.BookRepository;
import com.ua.amazonua.service.mapper.BookMapper;
import com.ua.amazonua.web.dto.PageDto;
import com.ua.amazonua.web.dto.BookCardDto;
import com.ua.amazonua.web.dto.BookDetailDto;
import com.ua.amazonua.web.dto.BookRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Реалізація {@link BookService}.
 *
 * ШАР: service (реалізація). Залежить від АБСТРАКЦІЙ:
 *  - {@link BookRepository} (інтерфейс сховища) — DIP,
 *  - {@link BookMapper} (мапінг у DTO) — SRP.
 * Залежності приходять через конструктор (IoC/DI).
 *
 * {@code @Transactional(readOnly = true)} на рівні класу тримає Hibernate-сесію
 * відкритою на час методу — тому мапінг у DTO встигає завантажити ліниві (LAZY)
 * колекції (images, characteristics) ДО закриття сесії. Без цього (і з open-in-view=false)
 * виникала б LazyInitializationException. Методи, що ЗМІНЮЮТЬ дані, перекривають це
 * на звичайну (read-write) транзакцію. Детально транзакції — на занятті 2/6.
 */
@Service
@Transactional(readOnly = true)
public class BookServiceImpl implements BookService {

    private final BookRepository repository;
    private final BookMapper mapper;

    public BookServiceImpl(BookRepository repository, BookMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public List<BookCardDto> findAll(String genre) {
        // лишаємо для сумісності з попередніми заняттями; делегуємо в загальний пошук
        return search(genre, null, null, null);
    }

    @Override
    public List<BookCardDto> search(String genre, BigDecimal minPrice, BigDecimal maxPrice, String q) {
        // порожні значення нормалізуємо в null, щоб відповідна умова не застосовувалась
        String cat = (genre == null || genre.isBlank()) ? null : genre;
        String query = (q == null || q.isBlank()) ? null : q;
        return repository.search(cat, minPrice, maxPrice, query).stream()
                .map(mapper::toCard)
                .toList();
    }

    @Override
    public PageDto<BookCardDto> searchPage(String genre, BigDecimal minPrice,
                                              BigDecimal maxPrice, String q, Pageable pageable) {
        String cat = (genre == null || genre.isBlank()) ? null : genre;
        String query = (q == null || q.isBlank()) ? null : q;
        Page<Book> page = repository.searchPage(cat, minPrice, maxPrice, query, pageable);
        // Spring-тип Page мапимо у власний вузький PageDto: вміст карток + метадані сторінки
        List<BookCardDto> content = page.getContent().stream().map(mapper::toCard).toList();
        return new PageDto<>(content, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Override
    public List<String> findCategories() {
        return repository.findCategories();
    }

    @Override
    public List<BookCardDto> findDiscounted() {
        // рядок view (id, title, price, image_url) → картка
        return repository.findDiscounted().stream()
                .map(r -> new BookCardDto(r.id(), r.title(), r.price(), r.imageUrl()))
                .toList();
    }

    @Override
    public PageDto<BookCardDto> findDiscountedPage(Pageable pageable) {
        // без сортування пагінація по поданню недетермінована — за замовчуванням упорядковуємо за ціною
        Pageable effective = pageable.getSort().isSorted()
                ? pageable
                : org.springframework.data.domain.PageRequest.of(
                        pageable.getPageNumber(), pageable.getPageSize(),
                        org.springframework.data.domain.Sort.by("price").ascending());
        var page = repository.findDiscountedPage(effective);
        List<BookCardDto> content = page.getContent().stream()
                .map(r -> new BookCardDto(r.id(), r.title(), r.price(), r.imageUrl()))
                .toList();
        return new PageDto<>(content, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Override
    public long countByGenre(String genre) {
        return repository.countByGenreFunction(genre);
    }

    @Override
    public BookDetailDto findById(Long id) {
        Book book = repository.findById(id)
                .orElseThrow(() -> new BookNotFoundException(id));
        return mapper.toDetail(book);
    }

    @Override
    @Transactional   // read-write: метод змінює дані
    public BookDetailDto create(BookRequest request) {
        Book book = mapper.toDomain(request);
        book.setId(null);                 // id призначить репозиторій
        Book saved = repository.save(book);
        return mapper.toDetail(saved);
    }

    @Override
    @Transactional
    public BookDetailDto update(Long id, BookRequest request) {
        // переконуємось, що товар існує (інакше 404)
        repository.findById(id)
                .orElseThrow(() -> new BookNotFoundException(id));
        Book book = mapper.toDomain(request);
        book.setId(id);                   // зберігаємо той самий id
        Book saved = repository.save(book);
        return mapper.toDetail(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        boolean removed = repository.deleteById(id);
        if (!removed) {
            throw new BookNotFoundException(id);
        }
    }
}
