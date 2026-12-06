# Source only from an explicitly opted-in interactive login prompt.
# The editor, admission hook and event sink are supplied by the app-owned runtime.
[[ $- == *i* && -z ${BLE_VERSION-} && -z ${_klyro_prompt_loaded-} ]] || return 0
[[ -n ${KLYRO_BLE_PATH-} && -r $KLYRO_BLE_PATH && ! -L $KLYRO_BLE_PATH &&
    -n ${KLYRO_PROMPT_ADMISSION-} && -r $KLYRO_PROMPT_ADMISSION &&
    ! -L $KLYRO_PROMPT_ADMISSION ]] || return 0
declare -F _klyro_prompt_record _klyro_prompt_suggest >/dev/null || return 0
source "$KLYRO_BLE_PATH" --attach=none --rcfile /dev/null || return 0
unset KLYRO_BLE_PATH
_klyro_prompt_loaded=1

# Only this provider may display a ghost. Do not convert an unaccepted ghost into
# input on Enter, End, word-right, or emacs movement aliases.
function ble/complete/auto-complete/source:klyro-prompt {
  local prefix=$_ble_edit_str candidate=
  [[ -n $prefix && $prefix != *[[:cntrl:]]* ]] &&
    ((_ble_edit_ind == ${#prefix})) || return 1
  _klyro_prompt_suggest "$prefix" || return 1
  [[ $candidate == "$prefix"* && $candidate != "$prefix" &&
    ${#candidate} -le 256 && $candidate != *[[:cntrl:]]* ]] || return 1
  ble/complete/auto-complete/enter h 0 "${candidate:${#prefix}}" '' "$candidate"
}

function ble/widget/auto_complete/klyro-prompt-right {
  if declare -F _klyro_prompt_candidate_current >/dev/null &&
      ! _klyro_prompt_candidate_current; then
    ble/widget/auto_complete/cancel-default
  else
    ble/widget/auto_complete/insert-on-end
  fi
}

_klyro_prompt_bind_completion() {
  _ble_complete_auto_source=(klyro-prompt)
  local key
  for key in C-f C-e end M-f C-right M-right S-RET S-C-m C-j C-RET; do
    ble-bind -m auto_complete -f "$key" auto_complete/cancel-default
  done
  ble-bind -m auto_complete -f right auto_complete/klyro-prompt-right
}

source "$KLYRO_PROMPT_ADMISSION" || return 0
unset KLYRO_PROMPT_ADMISSION
if declare -F _klyro_prompt_load_snapshot >/dev/null; then
  _klyro_prompt_load_snapshot
  blehook PRECMD+=_klyro_prompt_load_snapshot
fi
bleopt complete_auto_complete=1
bleopt complete_auto_delay=100
ble-import -C '_klyro_prompt_bind_completion' core-complete
ble-attach
