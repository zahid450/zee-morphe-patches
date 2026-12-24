package app.template.patches.beeper.premium

import app.morphe.patcher.Fingerprint

// The Beeper SDK reads the server's account caps from a JSON object ("max-accounts" and
// "max-accounts-per-bridge") and publishes them as two Integer flows; ChatAccountList turns those into
// ChatAccountListState.canAddAccount / maxAccountsPerBridge. The SDK class is R8-renamed, so it is found
// by the two JSON keys, which are protocol field names and cannot be renamed.
internal object SdkAccountCapsFingerprint : Fingerprint(
    returnType = "V",
    parameters = emptyList(),
    strings = listOf("max-accounts", "max-accounts-per-bridge"),
    // The serializer descriptor's <clinit> holds the same two keys.
    custom = { method, _ -> method.name != "<clinit>" && method.implementation != null },
)

// ChatAccountsRepo.chatAccountsState builds the remaining-accounts counters (ChatAccountsState) from
// the same "max-accounts" value. Up to 4.67.0 the coroutine class name was kept by R8
// (Lcom/beeper/bridge/ChatAccountsRepo$chatAccountsState$1;); in 4.70.2 it is renamed (Laf2; in the
// checked base APK), so the method is found by shape + strings instead: invokeSuspend(Object)Object
// holding both "max-accounts" and the unique log string "Returning new ChatAccountsState ".
internal object RepoAccountCapFingerprint : Fingerprint(
    name = "invokeSuspend",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Ljava/lang/Object;"),
    strings = listOf("max-accounts", "Returning new ChatAccountsState "),
)
