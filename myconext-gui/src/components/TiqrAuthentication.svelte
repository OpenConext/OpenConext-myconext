<script>
    import I18n from "../locale/I18n";
    import {manualResponse, pollAuthentication, startTiqrAuthentication} from "../api/index";
    import Spinner from "./Spinner.svelte";
    import {onDestroy, onMount, tick} from "svelte";
    import pushIcon from "../icons/undraw_Push_notifications_re_t84m.svg?raw";
    import ImageContainer from "./ImageContainer.svelte";
    import {poll, suspensionMinutes} from "../utils/poll";
    import {authenticationStatus} from "../constants/authenticationStatus";
    import critical from "../icons/critical.svg?raw";
    import Button from "./Button.svelte";

    export let onDone;

    let showSpinner = true;
    let timeOut = false;
    let failed = false;
    let qrCode = "";
    let url = "";
    let showQrCode = false;
    let showTOTPLink = false;
    let status;
    let successResult = null;
    let suspendedResult = null;
    let sessionKey = "";
    let onMobile = "ontouchstart" in document.documentElement;

    let refs = Array(6).fill("");
    let totp = Array(6).fill("");
    let wrongResponse = false;

    $: minutes = suspendedResult ? suspensionMinutes(suspendedResult["suspendedUntil"]) : null;

    onMount(() => {
        startTiqrAuthentication()
            .then(res => {
                showSpinner = false;
                qrCode = res.qr;
                url = res.url;
                sessionKey = res.sessionKey;
                showQrCode = !res.tiqrCookiePresent;
                status = authenticationStatus.PENDING;
                poll({
                    fn: () => pollAuthentication(sessionKey),
                    validate: res => {
                        const success = res.status === authenticationStatus.SUCCESS;
                        if (success) {
                            successResult = res;
                        }
                        suspendedResult = res.status === authenticationStatus.SUSPENDED ? res : null;
                        // Too many incorrect responses, a new authentication must be started
                        failed = res.status === authenticationStatus.FAILED;
                        return success || failed || timeOut;
                    },
                    interval: 1000,
                    maxAttempts: 60 * 5 // 5 minute timeout, the server does not accept responses after 5 minutes
                }).then(() => {
                    if (successResult) {
                        onDone?.({status: authenticationStatus.SUCCESS, sessionKey});
                    }
                }).catch(() => {
                    timeOut = true;
                    onDone?.({status: authenticationStatus.TIMEOUT, sessionKey});
                });
            });
    });

    const toggleShowTOTPLink = () => {
        showTOTPLink = !showTOTPLink;
        if (showTOTPLink) {
            tick().then(() => refs[0].focus().focus());
        }
    }

    const onKeyDownTotp = index => e => {
        if ((e.key === "Delete" || e.key === "Backspace") && index > 0 && e.target.value === "") {
            refs[index - 1].focus();
        }
        return true;
    }

    const onInputTotp = index => e => {
        const val = e.target.value;
        if (isNaN(val)) {
            e.target.value = "";
            return;
        }
        const newValue = [...totp];
        newValue[index] = val;
        totp = newValue;
        if (index !== 5) {
            tick().then(() => refs[index + 1].focus());
        } else {
            wrongResponse = false;
            showSpinner = true;
            manualResponse(sessionKey, totp.join(""))
                .then(() => {
                    wrongResponse = false;
                }).catch(res => {
                totp = Array(6).fill("");
                showSpinner = false;
                // 429: too many incorrect responses, the poll shows how long to wait
                wrongResponse = res.status !== 429;
                tick().then(() => refs[0].focus().focus());
            });
        }
    }

    onDestroy(() => timeOut = true);
</script>

<style lang="scss">

    .tiqr-authentication {
        width: 100%;
        display: flex;
        flex-direction: column;
        height: 100%;
    }

    h2 {
        padding: 20px 0 10px 0;
        color: var(--color-primary-green);
    }

    .mobile-qr-code {
        display: flex;
        flex-direction: column;

        .button-link-container {
            margin: auto;
        }
    }

    img.qr-code {
        cursor: none;
    }

    .on-mobile {
        margin-top: 15px;
    }

    .info-row {
        display: flex;
        align-items: center;

        &:not(:last-child) {
            margin-bottom: 15px;
        }

        span.note {
            font-weight: 600;
        }
    }

    p.time-out {
        margin-top: 20px;
    }

    div.totp-value-container {
        display: flex;
        margin-top: 15px;
        justify-content: space-between;

        input.totp-value {
            width: 40px;
            padding-left: 14px;
            height: 40px;
            font-size: 22px;
            border: 1px solid var(--color-primary-blue);
            border-radius: 2px;

            &[disabled] {
                background-color: rgba(239, 239, 239, 0.3);
                border: 1px solid rgba(118, 118, 118, 0.3);
            }
        }
    }

    div.error {
        display: flex;
        align-items: center;
        color: var(--color-primary-red);
        margin: 25px 0;
    }

    div.suspended {
        display: flex;
        flex-direction: column;
    }

    div.error span.svg {
        display: inline-block;
        margin-right: 10px;
    }

</style>

<div class="tiqr-authentication">
    {#if showSpinner}
        <Spinner/>
    {:else if failed}
        <h2 class="header">{I18n.t("UseApp.Failed")}</h2>
        <p class="time-out">
            <span>{I18n.t("UseApp.FailedInfoFirst")}</span>
            <a href="/"
               on:click|preventDefault|stopPropagation={() => window.location.reload(true)}>{I18n.t("UseApp.TimeOutInfoLink")}</a>
            <span>{I18n.t("UseApp.TimeOutInfoLast")}</span>
        </p>
    {:else if timeOut}
        <h2 class="header">{I18n.t("UseApp.TimeOut")}</h2>
        <p class="time-out">
            <span>{I18n.t("UseApp.TimeOutInfoFirst")}</span>
            <a href="/"
               on:click|preventDefault|stopPropagation={() => window.location.reload(true)}>{I18n.t("UseApp.TimeOutInfoLink")}</a>
            <span>{I18n.t("UseApp.TimeOutInfoLast")}</span>
        </p>
    {:else}
        {#if showQrCode}
            <h2 class="header">{I18n.t("UseApp.Scan")}</h2>
        {:else}
            <h2 class="header">{I18n.t("UseApp.Header")}</h2>
            <p class="explanation">{I18n.t("UseApp.Info")}</p>
        {/if}
        <ImageContainer icon={showQrCode ? null : pushIcon} margin={!showQrCode}>
            {#if showQrCode}
                {#if onMobile}
                    <div class="mobile-qr-code">
                        <a class="qr-code-link" href={url}>
                            <img class="qr-code" src="{qrCode}" alt="qr-code">
                        </a>
                        <div class="button-link-container">
                            <Button href={url}
                                    onClick={() => window.location.href = url}
                                    larger={true}
                                    label={I18n.t("UseApp.OpenEduIDApp")}/>
                        </div>
                    </div>
                {:else}
                    <img class="qr-code" src="{qrCode}" alt="qr-code">
                {/if}
            {/if}
        </ImageContainer>

        {#if showQrCode}
            <div class="info-row">
            <span class:on-mobile={onMobile}>{I18n.t("UseApp.Offline")}
                <a href="/qr"
                   on:click|preventDefault|stopPropagation={toggleShowTOTPLink}>{I18n.t("UseApp.OfflineLink")}</a>
            </span>
            </div>
            {#if showTOTPLink}
                <div class="totp-value-container">
                    {#each Array(6).fill("") as val, index}
                        <input type="text"
                               class="totp-value"
                               spellcheck="false"
                               id={`number-${index}`}
                               name={`number-${index}`}
                               disabled={(totp[index] || "").length === 0 && ((index !== 0 && totp[index - 1] === ""))}
                               maxlength={1}
                               value={totp[index] || ""}
                               on:input={onInputTotp(index)}
                               on:keydown={onKeyDownTotp(index)}
                               bind:this={refs[index]}/>
                    {/each}
                </div>
                {#if wrongResponse}
                    <div class="error">
                        <span class="svg">{@html critical}</span>
                        <span>{I18n.t("UseApp.ResponseIncorrect")}</span>
                    </div>
                {/if}
            {/if}
        {:else}
            <div class="info-row">
                <span>
                    <span class="note">{I18n.t("UseApp.NoNotification")}</span>
                    <a href="/qr"
                       on:click|preventDefault|stopPropagation={() => showQrCode = !showQrCode}>{I18n.t("UseApp.QrCodeLink")}</a>
                    <span>{I18n.t("UseApp.QrCodePostfix")}</span>
                </span>
            </div>
            <div class="info-row">
                <span>
                    <span class="note">{I18n.t("UseApp.Lost")}</span>
                    {@html I18n.t("UseApp.LostLink")}
                </span>
            </div>
        {/if}
        {#if suspendedResult}
            <div class="error">
                <span class="svg">{@html critical}</span>
                <div class="suspended">
                    <span>{I18n.t("UseApp.SuspendedResult")}</span>
                    {#if minutes > 0}
                        <span>{I18n.t("UseApp.AccountSuspended",
                            {
                                minutes: minutes,
                                plural: I18n.t(`useApp.${minutes === 1 ? "minute" : "minutes"}`)
                            }
                        )}</span>
                    {:else}
                        <span>{I18n.t("UseApp.AccountNotSuspended")}</span>
                    {/if}
                </div>
            </div>
        {/if}
    {/if}
</div>
