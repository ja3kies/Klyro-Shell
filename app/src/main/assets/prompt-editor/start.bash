# The APK installer places these assets in the opted-in session's private prefix.
[[ $- == *i* && -n ${KLYRO_PROMPT_MAILBOX-} && -z ${BLE_VERSION-} ]] || return 0
_klyro_prompt_root=$PREFIX/libexec/klyro-prompt
KLYRO_BLE_PATH=$_klyro_prompt_root/engine/ble.sh
KLYRO_PROMPT_ADMISSION=$_klyro_prompt_root/admission.bash
builtin source "$_klyro_prompt_root/mailbox.bash" || return 0
builtin source "$_klyro_prompt_root/editor.bash"
unset _klyro_prompt_root KLYRO_BLE_PATH KLYRO_PROMPT_ADMISSION
