package myconext.localidp;

import lombok.SneakyThrows;
import net.shibboleth.shared.resolver.CriteriaSet;
import net.shibboleth.shared.xml.SerializeSupport;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.common.SAMLVersion;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.core.Assertion;
import org.opensaml.saml.saml2.core.AuthnContextClassRef;
import org.opensaml.saml.saml2.core.AuthnRequest;
import org.opensaml.saml.saml2.core.Conditions;
import org.opensaml.saml.saml2.core.Issuer;
import org.opensaml.saml.saml2.core.RequestedAuthnContext;
import org.opensaml.saml.saml2.core.RequesterID;
import org.opensaml.saml.saml2.core.Response;
import org.opensaml.saml.saml2.core.Scoping;
import org.opensaml.saml.saml2.core.impl.AuthnContextClassRefBuilder;
import org.opensaml.saml.saml2.core.impl.AuthnRequestBuilder;
import org.opensaml.saml.saml2.core.impl.IssuerBuilder;
import org.opensaml.saml.saml2.core.impl.RequestedAuthnContextBuilder;
import org.opensaml.saml.saml2.core.impl.RequesterIDBuilder;
import org.opensaml.saml.saml2.core.impl.ScopingBuilder;
import org.opensaml.security.credential.Credential;
import org.opensaml.security.credential.UsageType;
import org.opensaml.security.credential.impl.KeyStoreCredentialResolver;
import org.opensaml.security.criteria.UsageCriterion;
import saml.DefaultSAMLService;
import saml.crypto.KeyStoreLocator;
import saml.model.SAMLConfiguration;
import saml.model.SAMLIdentityProvider;
import saml.model.SAMLServiceProvider;
import saml.parser.EncodingUtils;

import java.security.KeyStore;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The SAML service provider side of the local IdP flow, the role EngineBlock plays on SURFconext.
 */
public class LocalSpSamlService extends DefaultSAMLService {

    public record EncodedAuthnRequest(String id, String samlRequest) {
    }

    private final SAMLServiceProvider serviceProvider;
    private final String idpEntityId;

    /**
     * DefaultSAMLService validates responses with the credential of its identity provider, so it is constructed with
     * the key pair of the guest IdP. The same key pair signs the AuthnRequests and is published in the SP metadata.
     * The constructor bootstraps OpenSAML again, which is idempotent: every DefaultSAMLService parses with its own pool.
     */
    public LocalSpSamlService(String idpCertificate, String idpPrivateKey, String idpEntityId,
                              String spEntityId, String acsLocation) {
        super(new SAMLConfiguration(
                new SAMLIdentityProvider(idpCertificate, idpPrivateKey, idpEntityId),
                List.of(),
                true,
                true));
        this.idpEntityId = idpEntityId;
        this.serviceProvider = new SAMLServiceProvider(spEntityId, null);
        this.serviceProvider.setAcsLocation(acsLocation);
        this.serviceProvider.setCredential(signingCredential(spEntityId, idpCertificate, idpPrivateKey));
    }

    public String serviceProviderMetaData() {
        return super.serviceProviderMetaData(this.serviceProvider);
    }

    /**
     * Mirrors the AuthnRequest of EngineBlock: the OIDC client is the RequesterID, as the guest IdP releases the
     * attributes for the requester and not for the proxy.
     */
    @SneakyThrows
    public EncodedAuthnRequest createAuthnRequest(String destination,
                                                  boolean forceAuthn,
                                                  String requesterId,
                                                  List<String> authnContextClassRefs) {
        AuthnRequest authnRequest = new AuthnRequestBuilder().buildObject();
        String id = "A" + UUID.randomUUID();
        authnRequest.setID(id);
        authnRequest.setAssertionConsumerServiceURL(this.serviceProvider.getAcsLocation());
        authnRequest.setDestination(destination);
        authnRequest.setForceAuthn(forceAuthn);
        authnRequest.setIsPassive(false);
        authnRequest.setIssueInstant(Instant.now());
        authnRequest.setProtocolBinding(SAMLConstants.SAML2_POST_BINDING_URI);
        authnRequest.setVersion(SAMLVersion.VERSION_20);

        Issuer issuer = new IssuerBuilder().buildObject();
        issuer.setValue(this.serviceProvider.getEntityId());
        authnRequest.setIssuer(issuer);

        Scoping scoping = new ScopingBuilder().buildObject();
        RequesterID requesterID = new RequesterIDBuilder().buildObject();
        requesterID.setURI(requesterId);
        scoping.getRequesterIDs().add(requesterID);
        authnRequest.setScoping(scoping);

        if (!authnContextClassRefs.isEmpty()) {
            RequestedAuthnContext requestedAuthnContext = new RequestedAuthnContextBuilder().buildObject();
            authnContextClassRefs.forEach(value -> {
                AuthnContextClassRef authnContextClassRef = new AuthnContextClassRefBuilder().buildObject();
                authnContextClassRef.setURI(value);
                requestedAuthnContext.getAuthnContextClassRefs().add(authnContextClassRef);
            });
            authnRequest.setRequestedAuthnContext(requestedAuthnContext);
        }

        // Without a Signature query parameter, the guest IdP validates the enveloped signature of the AuthnRequest
        this.signObject(authnRequest, this.serviceProvider.getCredential());

        String xml = SerializeSupport.nodeToString(XMLObjectSupport.marshall(authnRequest));
        return new EncodedAuthnRequest(id, EncodingUtils.deflatedBase64encoded(xml));
    }

    /**
     * Parses the response, requires the signature of the guest IdP and validates the checks EngineBlock does.
     *
     * @throws IllegalArgumentException when the response can not be trusted
     */
    public Response parseValidatedResponse(String samlResponse, String authnRequestId) {
        Response response;
        try {
            response = super.parseResponse(samlResponse);
        } catch (ClassCastException e) {
            throw new IllegalArgumentException("SAMLResponse is not a Response");
        }
        require(authnRequestId.equals(response.getInResponseTo()), "InResponseTo does not match the AuthnRequest");
        require(this.serviceProvider.getAcsLocation().equals(response.getDestination()), "Destination does not match the ACS");
        require(response.getIssuer() != null && this.idpEntityId.equals(response.getIssuer().getValue()),
                "Issuer is not the guest IdP");
        Instant now = Instant.now();
        for (Assertion assertion : response.getAssertions()) {
            Conditions conditions = assertion.getConditions();
            require(conditions != null, "Assertion without Conditions");
            require(conditions.getNotOnOrAfter() == null || now.isBefore(conditions.getNotOnOrAfter()), "Assertion expired");
            require(conditions.getNotBefore() == null || !now.isBefore(conditions.getNotBefore()), "Assertion not yet valid");
            require(conditions.getAudienceRestrictions().stream()
                            .flatMap(restriction -> restriction.getAudiences().stream())
                            .anyMatch(audience -> this.serviceProvider.getEntityId().equals(audience.getURI())),
                    "Assertion is not intended for this SP");
        }
        return response;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }

    @SneakyThrows
    private static Credential signingCredential(String entityId, String certificate, String privateKey) {
        String password = UUID.randomUUID().toString();
        KeyStore keyStore = KeyStoreLocator.createKeyStore(entityId, certificate, privateKey, password);
        KeyStoreCredentialResolver resolver = new KeyStoreCredentialResolver(
                keyStore, Map.of(entityId, password), UsageType.SIGNING);
        return resolver.resolveSingle(new CriteriaSet(new EntityIdCriterion(entityId), new UsageCriterion(UsageType.SIGNING)));
    }
}
