<script>
    import I18n from "../locale/I18n";
    import {onMount} from 'svelte';
    import {conf, links} from "../stores/conf";
    import Button from "../components/Button.svelte";
    import Verification from "../components/Verification.svelte";
    import {fetchServiceNameByHash} from "../api";
    import Spinner from "../components/Spinner.svelte";
    import {proceed} from "../utils/sso";
    import {sanitizeExplanation} from "../utils/constants";

    let serviceName = null;
    let explanation = "info";
    let showSpinner = true;

    onMount(() => {
        $links.displayBackArrow = false;

        const urlSearchParams = new URLSearchParams(window.location.search);
        explanation = sanitizeExplanation(urlSearchParams.get("explanation"));
        const hash = urlSearchParams.get('h')
        fetchServiceNameByHash(hash).then(res => {
            serviceName = res.name;
            showSpinner = false;
        });

    });

</script>

<style>
    h2 {
        margin: 0 0 30px  0;
        font-size: 32px;
        color: var(--color-primary-green);
    }

</style>
{#if showSpinner}
    <Spinner/>
{/if}
<h2 class="green">{I18n.t("ConfirmStepup.Header")}</h2>
<Verification explanation={explanation} verified={true}/>
<Button href="/proceed" onClick={() => proceed($conf.magicLinkUrl)}
        className="full"
        label={I18n.t("ConfirmStepup.Proceed", {name: serviceName})}/>
