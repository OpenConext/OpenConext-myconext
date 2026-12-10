export const mrcc = "mrcc";
// Allowlist of the explanation keywords the server can send (see myconext.security.ACR#explanationKeyWord).
// Must match the keys in StepUpExplanation / StepUpVerification of the locale files.
export const stepUpExplanations = [
    "info",
    "linked_institution",
    "validate_names",
    "validate_names_external",
    "affiliation_student",
    "profile_mfa",
    "any_link"
];

export const sanitizeExplanation = explanation =>
    stepUpExplanations.includes(explanation) ? explanation : "info";
