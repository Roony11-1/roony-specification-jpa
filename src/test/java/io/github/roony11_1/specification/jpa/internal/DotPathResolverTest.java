package io.github.roony11_1.specification.jpa.internal;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SuppressWarnings({"rawtypes", "unchecked"})
class DotPathResolverTest
{
    private final DotPathResolver resolver = new DotPathResolver();
    private Root<?> root;

    @BeforeEach
    void setUp()
    {
        root = mock(Root.class);
    }

    @Test
    void simpleFieldResolvesDirectly()
    {
        Path<?> name = mock(Path.class);
        when(root.get("name")).thenReturn((Path) name);

        assertThat(resolver.resolve(root, "name")).isSameAs(name);
    }

    @Test
    void nestedPathResolvesSegmentBySegment()
    {
        Path<?> brand = mock(Path.class);
        Path<?> address = mock(Path.class);
        Path<?> city = mock(Path.class);

        when(root.get("brand")).thenReturn((Path) brand);
        when(brand.get("address")).thenReturn((Path) address);
        when(address.get("city")).thenReturn((Path) city);

        assertThat(resolver.resolve(root, "brand.address.city")).isSameAs(city);
    }

    @Test
    void nullFieldIsInvalidField()
    {
        assertThatThrownBy(() -> resolver.resolve(root, null))
                .isInstanceOf(FilterException.class)
                .extracting(e -> ((FilterException) e).getCode())
                .isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void blankFieldIsInvalidField()
    {
        assertThatThrownBy(() -> resolver.resolve(root, "   "))
                .isInstanceOf(FilterException.class)
                .extracting(e -> ((FilterException) e).getCode())
                .isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void emptySegmentIsInvalidField()
    {
        // "brand..name" produce un segmento vacio; path.get("") suele fallar
        Path<?> brand = mock(Path.class);
        when(root.get("brand")).thenReturn((Path) brand);
        when(brand.get("")).thenThrow(new IllegalArgumentException("unknown"));

        assertThatThrownBy(() -> resolver.resolve(root, "brand..name"))
                .isInstanceOf(FilterException.class)
                .extracting(e -> ((FilterException) e).getCode())
                .isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void unknownSegmentIsInvalidField()
    {
        when(root.get("nope")).thenThrow(new IllegalArgumentException("unknown attribute"));

        assertThatThrownBy(() -> resolver.resolve(root, "nope"))
                .isInstanceOf(FilterException.class)
                .extracting(e -> ((FilterException) e).getCode())
                .isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void unknownNestedSegmentIsInvalidField()
    {
        Path<?> brand = mock(Path.class);
        when(root.get("brand")).thenReturn((Path) brand);
        when(brand.get("nope")).thenThrow(new IllegalArgumentException("unknown attribute"));

        assertThatThrownBy(() -> resolver.resolve(root, "brand.nope"))
                .isInstanceOf(FilterException.class)
                .extracting(e -> ((FilterException) e).getCode())
                .isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void defaultResolverReturnsDotPathResolver()
    {
        assertThat(io.github.roony11_1.specification.jpa.PathResolver.defaultResolver())
                .isInstanceOf(DotPathResolver.class);
    }
}
