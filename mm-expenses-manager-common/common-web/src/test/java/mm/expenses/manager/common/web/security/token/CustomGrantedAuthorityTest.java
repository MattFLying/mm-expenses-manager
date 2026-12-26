package mm.expenses.manager.common.web.security.token;

import mm.expenses.manager.common.utils.security.Permission;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class CustomGrantedAuthorityTest {

    @Test
    void shouldThrowException_whenPermissionIsNull() {
        assertThatThrownBy(() -> new CustomGrantedAuthority(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A granted permission is required");
    }

    @EnumSource(Permission.class)
    @ParameterizedTest
    void shouldInitializeFieldsAndReturnCorrectValues(final Permission permission) {
        // when
        final var authority = new CustomGrantedAuthority(permission.name());

        // then
        assertThat(authority.getPermission()).isEqualTo(permission);
        assertThat(authority.getGroup()).isEqualTo(permission.getGroup());
        assertThat(authority.getRole()).isEqualTo(permission.getRole());
        assertThat(authority.getAuthority()).isEqualTo(permission.getPermission());
        assertThat(authority.toString()).isEqualTo(permission.getRole());
    }

    @EnumSource(Permission.class)
    @ParameterizedTest
    void shouldBeEqualToSelf(final Permission permission) {
        // when
        final var authority = new CustomGrantedAuthority(permission.name());

        // then
        assertThat(authority.equals(authority)).isTrue();
    }

    @EnumSource(Permission.class)
    @ParameterizedTest
    void shouldNotBeEqualNullOrDifferentClass(final Permission permission) {
        // when
        final var authority = new CustomGrantedAuthority(permission.name());

        // then
        assertThat(authority.equals(null)).isFalse();
        assertThat("Some String".equals(authority)).isFalse();
    }

    @EnumSource(Permission.class)
    @ParameterizedTest
    void shouldBeEqual_whenAllComponentsMatch(final Permission permission) {
        // when
        final var authority1 = new CustomGrantedAuthority(permission.name());
        final var authority2 = new CustomGrantedAuthority(permission.name());

        // then
        assertThat(authority1).isEqualTo(authority2);
        assertThat(authority1.hashCode()).isEqualTo(authority2.hashCode());
    }

    @EnumSource(Permission.class)
    @ParameterizedTest
    void shouldNotBeEqual_whenPermissionsDiffer(final Permission permission) {
        // given
        final var anotherPermission = Arrays.stream(Permission.values()).filter(value->!value.equals(permission)).findFirst().orElse(permission).name();

        // when
        final var authority1 = new CustomGrantedAuthority(permission.name());
        final var authority2 = new CustomGrantedAuthority(anotherPermission);

        // then
        assertThat(authority1).isNotEqualTo(authority2);
    }

    @EnumSource(Permission.class)
    @ParameterizedTest
    void shouldNotBeEqual_whenGroupsDiffer(final Permission permission) {
        // given
        final var anotherPermission = Arrays.stream(Permission.values()).filter(value->!value.getGroup().equals(permission.getGroup())).findFirst().orElse(permission).name();

        // when
        final var authority1 = new CustomGrantedAuthority(permission.name());
        final var authority2 = new CustomGrantedAuthority(anotherPermission);

        // then
        assertThat(authority1).isNotEqualTo(authority2);
    }

    @EnumSource(Permission.class)
    @ParameterizedTest
    void shouldNotBeEqual_whenRolesDiffer(final Permission permission) {
        // given
        final var anotherPermission = Arrays.stream(Permission.values()).filter(value->!value.getRole().equals(permission.getRole())).findFirst().orElse(permission).name();

        // when
        final var authority1 = new CustomGrantedAuthority(permission.name());
        final var authority2 = new CustomGrantedAuthority(anotherPermission);

        // then
        assertThat(authority1).isNotEqualTo(authority2);
    }

}
