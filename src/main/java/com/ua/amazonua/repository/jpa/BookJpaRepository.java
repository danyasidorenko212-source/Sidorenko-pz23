package com.ua.amazonua.repository.jpa;

import com.ua.amazonua.domain.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

/**
 * Spring Data JPA репозиторій для {@link Book}.
 *
 * ШАР: repository/jpa. Успадкування від {@link JpaRepository} дає готові методи
 * (findAll, findById, save, deleteById, deleteAll...) — реалізацію генерує Spring Data.
 *
 * Це НЕ наш доменний інтерфейс {@code BookRepository}. Його поєднує з доменним
 * контрактом адаптер {@code JpaBookRepositoryAdapter} — так зберігається DIP.
 */
public interface BookJpaRepository extends JpaRepository<Book, Long> {

    List<Book> findByGenreIgnoreCase(String genre);

    /**
     * Комбінований пошук/фільтр для панелі фільтрів UI.
     * Кожен критерій ОПЦІЙНИЙ: якщо параметр null — умова не застосовується
     * (патерн "(:param IS NULL OR ...)").
     *
     * ВАЖЛИВО (навчальний акцент заняття): пошук за текстом тут зроблено через SQL LIKE
     * по полю title — це примітив. LIKE шукає ПІДРЯДОК буква-в-букву: не розуміє словоформ,
     * синонімів, помилок, не ранжує за релевантністю і на великих обсягах повільний
     * (повний скан без індексу). Тобто повноцінний повнотекстовий пошук у реляційній БД
     * через LIKE зробити по-людськи НЕМОЖЛИВО. Нормальне рішення — повнотекстовий пошук
     * PostgreSQL (tsvector, заняття 2/4) або пошуковий рушій OpenSearch (заняття 3/1).
     */
    @Query("""
            SELECT p FROM Book p
            WHERE (:genrePattern IS NULL OR LOWER(p.genre) LIKE CAST(:genrePattern AS string))
              AND (:minPrice IS NULL OR p.price >= :minPrice)
              AND (:maxPrice IS NULL OR p.price <= :maxPrice)
              AND (:qPattern IS NULL OR LOWER(p.title) LIKE CAST(:qPattern AS string))
            ORDER BY p.id
            """)
    List<Book> search(@Param("genrePattern") String genrePattern,
                         @Param("minPrice") BigDecimal minPrice,
                         @Param("maxPrice") BigDecimal maxPrice,
                         @Param("qPattern") String qPattern);

    /** Унікальні непорожні категорії (для випадаючого списку фільтра на UI). */
    @Query("SELECT DISTINCT p.genre FROM Book p WHERE p.genre IS NOT NULL ORDER BY p.genre")
    List<String> findDistinctCategories();

    /**
     * Заняття 2/2: ПАГІНОВАНИЙ пошук/фільтр. Той самий набір опційних критеріїв, що й у
     * {@link #search}, але результат — {@link Page} зі сторінкою записів і метаданими
     * (загальна кількість елементів/сторінок). Сортування НЕ зашито в запит (немає
     * ORDER BY) — його задає {@link Pageable} (параметр ?sort=...).
     *
     * Для {@code Page} Spring Data потрібен ще й запит підрахунку загальної кількості —
     * його задаємо явно через {@code countQuery}, щоб рахувати за тими самими критеріями.
     */
    @Query(value = """
            SELECT p FROM Book p
            WHERE (:genrePattern IS NULL OR LOWER(p.genre) LIKE CAST(:genrePattern AS string))
              AND (:minPrice IS NULL OR p.price >= :minPrice)
              AND (:maxPrice IS NULL OR p.price <= :maxPrice)
              AND (:qPattern IS NULL OR LOWER(p.title) LIKE CAST(:qPattern AS string))
            """,
            countQuery = """
            SELECT count(p) FROM Book p
            WHERE (:genrePattern IS NULL OR LOWER(p.genre) LIKE CAST(:genrePattern AS string))
              AND (:minPrice IS NULL OR p.price >= :minPrice)
              AND (:maxPrice IS NULL OR p.price <= :maxPrice)
              AND (:qPattern IS NULL OR LOWER(p.title) LIKE CAST(:qPattern AS string))
            """)
    Page<Book> searchPage(@Param("genrePattern") String genrePattern,
                             @Param("minPrice") BigDecimal minPrice,
                             @Param("maxPrice") BigDecimal maxPrice,
                             @Param("qPattern") String qPattern,
                             Pageable pageable);

    /**
     * Заняття 2/2 (ОГЛЯДОВО): читання SQL-view (VIEW) books_discounted через
     * НАТИВНИЙ запит. View створює міграція Liquibase; тут ми лише читаємо його як
     * звичайну таблицю. nativeQuery=true означає «це справжній SQL, не JPQL».
     */
    @Query(value = "SELECT id, title, price, image_url FROM books_discounted ORDER BY price", nativeQuery = true)
    List<Object[]> findDiscountedView();

    /**
     * Заняття 2/2: ПАГІНОВАНЕ читання того самого view. Для нативного запиту з {@link Page}
     * обов'язковий окремий {@code countQuery}. Кожен рядок — Object[] {id, title, price, image_url}.
     */
    @Query(value = "SELECT id, title, price, image_url FROM books_discounted",
            countQuery = "SELECT count(*) FROM books_discounted",
            nativeQuery = true)
    Page<Object[]> findDiscountedViewPage(Pageable pageable);

    /**
     * Заняття 2/2 (ОГЛЯДОВО): виклик збереженої ФУНКЦІЇ count_books_by_genre(text),
     * яку створює міграція Liquibase. Нативний запит повертає одне число.
     */
    @Query(value = "SELECT count_books_by_genre(:genre)", nativeQuery = true)
    long countByGenreFunction(@Param("genre") String genre);
}
