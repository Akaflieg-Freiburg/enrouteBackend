package de.akaflieg_freiburg.enroute.backend.weather.mock;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.context.annotation.Import;

/**
 * Runs the test against the WireMock DWD mock with the data from {@code mock/dwd/} (started once
 * per test run), see {@link DwdMockConfiguration}.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
@Import(DwdMockConfiguration.class)
public @interface WithDwdMock {
}
