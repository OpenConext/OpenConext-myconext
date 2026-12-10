<script>
    import I18n from "../locale/I18n";
    import {onMount} from 'svelte';
    import Button from "../components/Button.svelte";
    import Verification from "../components/Verification.svelte";
    import {fetchServiceName, iDINIssuers} from "../api";
    import Spinner from "../components/Spinner.svelte";
    import {conf, links} from "../stores/conf";
    import {escapeHtml} from "../utils/utils";
    import VerifyChoice from "../verify/VerifyChoice.svelte";
    import {sanitizeExplanation} from "../utils/constants";

    export let id;

    let explanation = "info";
    let serviceName = null;
    let showSpinner = true;
    let showChooseOptions = false;
    let issuers = [];
    let isExternalNameValidation = false;
    let isLinkedInstitutionRequired = false;

    onMount(() => {
        $links.displayBackArrow = false;
        const urlSearchParams = new URLSearchParams(window.location.search);
        explanation = sanitizeExplanation(urlSearchParams.get("explanation"));
        isExternalNameValidation = explanation === "validate_names_external";
        isLinkedInstitutionRequired = explanation === "linked_institution";

        const retry = urlSearchParams.get("retry");
        if (retry) {
            isExternalNameValidation = true;
            showChooseOptions = true;
        }
        fetchServiceName(id).then(res => {
            serviceName = res.name;
            showSpinner = false;
        });
        if ($conf.featureIdVerify) {
            iDINIssuers().then(res => issuers = res);
        }
    });

    const proceed = () => {
        /*
         * We have several options here. Either the $conf.featureIdVerify is set to False and we
         * right away proceed to the WAYF. Or the requested ACR is https://eduid.nl/trust/validate-names-external
         * and the feature toggle $conf.featureIdVerify is True then we show only the bank chooser or
         * we show all options. There is no need to switch
         */
        if (!$conf.featureIdVerify) {
            //proceed to WAYF right away
            window.location.href = `/myconext/api/idp/oidc/account/${id}`;
        } else {
            showChooseOptions = true;
        }
    };

    const addInstitution = () => {
        //proceed to WAYF right away
        window.location.href = `/myconext/api/idp/oidc/account/${id}`;
    }

    const addBank = bankId => {
        const bankIdParam = `&bankId=${bankId}`;
        window.location.href = `/myconext/api/idp/verify/link/${id}?idpScoping=idin${bankIdParam}`;
    }

    const addEuropean = () => {
        window.location.href = `/myconext/api/idp/verify/link/${id}?idpScoping=eherkenning`;
    }

</script>

<style>
    h2 {
        margin: 0 0 30px  0;
        font-size: 32px;
        color: var(--color-primary-green);
    }

    p.info {
        margin-bottom: 30px;
    }

</style>
{#if showSpinner}
    <Spinner/>
{/if}
<div class="home">
    <div class="card">
        {#if showChooseOptions}
            <VerifyChoice addBank={addBank}
                          addEuropean={addEuropean}
                          addInstitution={addInstitution}
                          issuers={issuers}
                          id={id}
                          showInstitutionOption={!isExternalNameValidation}
                          otherOptionsAllowed={!isLinkedInstitutionRequired}
                          serviceName={serviceName}
                          serviceDeskActive={$conf.featureServiceDeskActive}
            />
        {:else}
            <h2>{I18n.t("Stepup.Header")}</h2>
            <p class="info">{@html I18n.t("stepup.info", {name: escapeHtml(serviceName)})}</p>
            <Verification explanation={explanation} verified={false}/>
            <Button href="/proceed" onClick={() => proceed(false)}
                    className="full"
                    label={I18n.t("stepup.link")}/>
        {/if}
    </div>
</div>
