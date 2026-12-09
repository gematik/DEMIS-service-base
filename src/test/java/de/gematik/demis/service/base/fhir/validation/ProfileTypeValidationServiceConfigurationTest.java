package de.gematik.demis.service.base.fhir.validation;

/*-
 * #%L
 * service-base
 * %%
 * Copyright (C) 2025 - 2026 gematik GmbH
 * %%
 * Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the
 * European Commission – subsequent versions of the EUPL (the "Licence").
 * You may not use this work except in compliance with the Licence.
 *
 * You find a copy of the Licence in the "Licence" file or at
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the Licence is distributed on an "AS IS" basis,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either expressed or implied.
 * In case of changes by gematik find details in the "Readme" file.
 *
 * See the Licence for the specific language governing permissions and limitations under the Licence.
 *
 * *******
 *
 * For additional notes and disclaimer from gematik and in case of changes by gematik,
 * find details in the "Readme" file.
 * #L%
 */

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ProfileTypeValidationServiceConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner().withUserConfiguration(ProfileTypeValidationService.class);

  @Test
  void shouldNotCreateServiceWhenPropertyIsMissing() {
    contextRunner.run(
        context -> assertThat(context).doesNotHaveBean(ProfileTypeValidationService.class));
  }

  @Test
  void shouldCreateServiceWhenPropertyIsSet() {
    contextRunner
        .withPropertyValues("base.fhir.validation.profile=https://example.org/profile")
        .run(context -> assertThat(context).hasSingleBean(ProfileTypeValidationService.class));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "   "})
  void shouldFailStartupWhenPropertyIsBlank(final String value) {
    contextRunner
        .withPropertyValues("base.fhir.validation.profile=" + value)
        .run(
            context ->
                assertThat(context)
                    .hasFailed()
                    .getFailure()
                    .rootCause()
                    .isInstanceOf(InvalidConfigurationPropertyValueException.class)
                    .hasMessageContaining("base.fhir.validation.profile"));
  }
}
