/** Voice direction tags such as "[warm]" or "[softly]" are for the voice, not for the screen. */
export const stripVoiceTags = (text: string) => text.replace(/\[[^\]\n]{1,40}\]\s*/g, '').replace(/[ \t]+\n/g, '\n').trim()
