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

import de.gematik.demis.service.base.error.ServiceException;
import jakarta.annotation.PostConstruct;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.r4.model.Bundle;
import org.hl7.fhir.r4.model.CanonicalType;
import org.hl7.fhir.r4.model.Meta;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Enables the validation of the profile type of a notification. */
@Service
@ConditionalOnProperty(name = "base.fhir.validation.profile")
public class ProfileTypeValidationService {

  private static final String ERROR_CODE_PROFILE_NOT_SUPPORTED = "PROFILE_NOT_SUPPORTED";

  @Value("${base.fhir.validation.profile}")
  private String validProfileType;

  private Pattern pattern;

  @PostConstruct
  void init() {
    if (validProfileType == null || validProfileType.isBlank()) {
      throw new InvalidConfigurationPropertyValueException(
          "base.fhir.validation.profile",
          validProfileType,
          "must not be blank. Remove the property to remove profile type validation service from context.");
    }

    pattern =
        Pattern.compile("(?s)meta.*profile.*" + Pattern.quote(validProfileType) + "(?!\\w|/)");
  }

  /**
   * Checks whether the expected profile is mentioned in the notification. This is a prerequisite
   * for validation. It does not ensure that the notification is of the expected profile type.
   *
   * @param notification The notification.
   * @throws ServiceException If the expected profile is not mentioned in the notification.
   */
  public void preCheckProfile(final String notification) {
    final Matcher matcher = pattern.matcher(notification);
    if (!matcher.find()) {
      throwServiceExceptionOnInvalidProfile("bundle profile not supported or missing (pre-check).");
    }
  }

  /**
   * Checks whether the notification has the expected profile type. It is assumed that the
   * notification has already been validated by the validation service.
   *
   * @param notification The notification which has successfully passed validation by the validation
   *     service.
   * @throws ServiceException If the notification does not have the expected profile type.
   */
  public void postCheckProfile(final Bundle notification) {
    final Meta meta = notification.getMeta();
    if (meta != null) {
      final List<CanonicalType> canonicalTypes = meta.getProfile();
      if (!canonicalTypes.isEmpty()) {
        final boolean profileTypeIsContained =
            canonicalTypes.stream()
                .map(CanonicalType::asStringValue)
                .anyMatch(profileType -> validProfileType.equals(profileType));
        if (profileTypeIsContained) {
          return;
        } else {
          throwServiceExceptionOnInvalidProfile("bundle profile not supported (post-check).");
        }
      }
    }
    throwServiceExceptionOnInvalidProfile("bundle profile missing (post-check).");
  }

  private void throwServiceExceptionOnInvalidProfile(final String details) {
    throw new ServiceException(
        HttpStatus.UNPROCESSABLE_CONTENT, ERROR_CODE_PROFILE_NOT_SUPPORTED, details);
  }
}
