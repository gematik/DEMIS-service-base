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
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.uhn.fhir.context.FhirContext;
import de.gematik.demis.service.base.error.ServiceException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.hl7.fhir.r4.model.Bundle;
import org.hl7.fhir.r4.model.CanonicalType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;

@SpringBootTest(
    classes = ProfileTypeValidationService.class,
    properties = {
      "base.fhir.validation.profile=https://demis.rki.de/fhir/igs/StructureDefinition/NotificationBundleSequence"
    })
class ProfileTypeValidationServiceTest {

  private static final String PATH_TO_VALID_NOTIFICATION_JSON =
      "src/test/resources/testdata/igs_valid.json";
  private static final String PATH_TO_VALID_NOTIFICATION_XML =
      "src/test/resources/testdata/igs_valid.xml";
  private static final String PATH_TO_VALID_NOTIFICATION_NDJSON =
      "src/test/resources/testdata/igs_valid.ndjson";
  private static final String PATH_TO_INVALID_NOTIFICATION_PRECHECK_JSON =
      "src/test/resources/testdata/igs_invalid_precheck.json";
  private static final String PATH_TO_INVALID_NOTIFICATION_PRECHECK_XML =
      "src/test/resources/testdata/igs_invalid_precheck.xml";
  private static final String PATH_TO_INVALID_NOTIFICATION_POSTCHECK_JSON =
      "src/test/resources/testdata/igs_invalid_postcheck.json";
  private static final String PATH_TO_INVALID_NOTIFICATION_POSTCHECK_XML =
      "src/test/resources/testdata/igs_invalid_postcheck.xml";
  private static final String VALID_PROFILE_TYPE =
      "https://demis.rki.de/fhir/igs/StructureDefinition/NotificationBundleSequence";
  private static final String INVALID_PROFILE_TYPE =
      "https://demis.rki.de/fhir/igs/StructureDefinition/NotificationSequence";

  @Autowired ProfileTypeValidationService profileTypeValidationService;

  @SneakyThrows
  @ParameterizedTest
  @ValueSource(
      strings = {
        PATH_TO_VALID_NOTIFICATION_JSON,
        PATH_TO_VALID_NOTIFICATION_XML,
        PATH_TO_VALID_NOTIFICATION_NDJSON
      })
  void shouldPreCheckProfileSuccessfully(String pathToNotification) {
    final String notification = readFileAsString(pathToNotification);
    assertThatCode(() -> profileTypeValidationService.preCheckProfile(notification))
        .doesNotThrowAnyException();
  }

  private String readFileAsString(final String fileName) throws IOException {
    return Files.readString(Path.of(fileName), StandardCharsets.UTF_8);
  }

  @SneakyThrows
  @ParameterizedTest
  @ValueSource(
      strings = {
        PATH_TO_INVALID_NOTIFICATION_PRECHECK_JSON,
        PATH_TO_INVALID_NOTIFICATION_PRECHECK_XML
      })
  void shouldThrowServiceExceptionOnInvalidPreCheck(String pathToNotification) {
    final String notification = readFileAsString(pathToNotification);
    assertThatThrownBy(() -> profileTypeValidationService.preCheckProfile(notification))
        .isInstanceOfSatisfying(
            ServiceException.class,
            exception ->
                assertServiceException(
                    exception, "bundle profile not supported or missing (pre-check)."));
  }

  private void assertServiceException(final ServiceException exception, final String details) {
    assertThat(exception.getResponseStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    assertThat(exception.getErrorCode()).isEqualTo("PROFILE_NOT_SUPPORTED");
    assertThat(exception.getMessage()).isEqualTo(details);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        // lastUpdated between meta and profile
        "\"meta\":{\"lastUpdated\":\"2024-07-12T14:25:34.454+02:00\",\"profile\":[\"https://demis.rki.de/fhir/igs/StructureDefinition/NotificationBundleSequence\"]},",
        "<meta><lastUpdated value=\"2023-01-14T08:16:01.000+01:00\"></lastUpdated><profile value=\"https://demis.rki.de/fhir/igs/StructureDefinition/NotificationBundleSequence\"></profile>",
        // new lines in front of meta
        "\n\n\"meta\":{\"profile\":[\"https://demis.rki.de/fhir/igs/StructureDefinition/NotificationBundleSequence\"]},",
        "\n\n<meta><profile value=\"https://demis.rki.de/fhir/igs/StructureDefinition/NotificationBundleSequence\"></profile>",
      })
  void shouldPassRegularExpressionInPreCheck(final String string) {
    assertThatCode(() -> profileTypeValidationService.preCheckProfile(string))
        .doesNotThrowAnyException();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        // profile URL has unexpected characters added at the end
        "\"meta\":{\"profile\":[\"https://demis.rki.de/fhir/igs/StructureDefinition/NotificationBundleSequenceUnexpectedCharacters\"]},",
        "<meta> <profile value=\"https://demis.rki.de/fhir/igs/StructureDefinition/NotificationBundleSequenceUnexpectedCharacters\"></profile>",
        // profile URL has an unexpected path added at the end
        "\"meta\":{\"profile\":[\"https://demis.rki.de/fhir/igs/StructureDefinition/NotificationBundleSequence/UnexpectedPath\"]},",
        "<meta> <profile value=\"https://demis.rki.de/fhir/igs/StructureDefinition/NotificationBundleSequence/UnexpectedPath\"></profile>"
      })
  void shouldFailRegularExpressionInPreCheck(final String string) {
    assertThatThrownBy(() -> profileTypeValidationService.preCheckProfile(string))
        .isInstanceOfSatisfying(
            ServiceException.class,
            exception ->
                assertServiceException(
                    exception, "bundle profile not supported or missing (pre-check)."));
  }

  @SneakyThrows
  @ParameterizedTest
  @ValueSource(strings = {PATH_TO_VALID_NOTIFICATION_JSON, PATH_TO_VALID_NOTIFICATION_XML})
  void shouldPostCheckProfileSuccessfully(String pathToNotification) {
    final Bundle notification = convertStringToBundle(readFileAsString(pathToNotification));
    assertThatCode(() -> profileTypeValidationService.postCheckProfile(notification))
        .doesNotThrowAnyException();
  }

  private Bundle convertStringToBundle(final String notification) {
    final FhirContext fhirContext = FhirContext.forR4Cached();
    if (notification.startsWith("<")) {
      return fhirContext.newXmlParser().parseResource(Bundle.class, notification);
    } else {
      return fhirContext.newJsonParser().parseResource(Bundle.class, notification);
    }
  }

  @SneakyThrows
  @ParameterizedTest
  @ValueSource(
      strings = {
        PATH_TO_INVALID_NOTIFICATION_POSTCHECK_JSON,
        PATH_TO_INVALID_NOTIFICATION_POSTCHECK_XML
      })
  void shouldThrowServiceExceptionOnInvalidPostCheck(String pathToNotification) {
    final Bundle notification = convertStringToBundle(readFileAsString(pathToNotification));
    assertThatThrownBy(() -> profileTypeValidationService.postCheckProfile(notification))
        .isInstanceOfSatisfying(
            ServiceException.class,
            exception ->
                assertServiceException(exception, "bundle profile not supported (post-check)."));
  }

  @SneakyThrows
  @Test
  void shouldThrowServiceExceptionOnNoMeta() {
    final Bundle notification =
        convertStringToBundle(readFileAsString(PATH_TO_VALID_NOTIFICATION_JSON));
    notification.setMeta(null);
    assertThatThrownBy(() -> profileTypeValidationService.postCheckProfile(notification))
        .isInstanceOfSatisfying(
            ServiceException.class,
            exception -> assertServiceException(exception, "bundle profile missing (post-check)."));
  }

  @SneakyThrows
  @Test
  void shouldThrowServiceExceptionOnNoCanonicalType() {
    final Bundle notification =
        convertStringToBundle(readFileAsString(PATH_TO_VALID_NOTIFICATION_JSON));
    notification.getMeta().setProfile(null);
    assertThatThrownBy(() -> profileTypeValidationService.postCheckProfile(notification))
        .isInstanceOfSatisfying(
            ServiceException.class,
            exception -> assertServiceException(exception, "bundle profile missing (post-check)."));
  }

  @SneakyThrows
  @ParameterizedTest
  @CsvSource({
    VALID_PROFILE_TYPE + "," + INVALID_PROFILE_TYPE,
    INVALID_PROFILE_TYPE + "," + VALID_PROFILE_TYPE,
  })
  void shouldPostCheckSuccessfullyWithMultipleProfiles(
      final String firstProfile, final String secondProfile) {
    final Bundle notification =
        convertStringToBundle(readFileAsString(PATH_TO_VALID_NOTIFICATION_JSON));
    final CanonicalType firstCanonicalType = new CanonicalType();
    firstCanonicalType.setValueAsString(firstProfile);
    final CanonicalType secondCanonicalType = new CanonicalType();
    secondCanonicalType.setValueAsString(secondProfile);
    final List<CanonicalType> canonicalTypes = List.of(firstCanonicalType, secondCanonicalType);
    notification.getMeta().setProfile(canonicalTypes);
    assertThatCode(() -> profileTypeValidationService.postCheckProfile(notification))
        .doesNotThrowAnyException();
  }
}
