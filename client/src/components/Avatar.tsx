import { memberColor } from '../lib'

interface Props {
  nickname: string
  imageUrl: string | null
  /** 멤버 색 번호. 없으면 기본 색 */
  colorIndex?: number
  size?: number
}

/** 프로필 사진, 없으면 이름 첫 글자 */
export default function Avatar({ nickname, imageUrl, colorIndex, size = 36 }: Props) {
  const style = {
    width: size,
    height: size,
    fontSize: Math.round(size * 0.42),
    ['--c' as string]: colorIndex == null ? 'var(--accent)' : memberColor(colorIndex),
  }
  if (imageUrl) {
    return <img className="avatar" src={imageUrl} alt="" style={style} referrerPolicy="no-referrer" />
  }
  return (
    <span className="avatar" style={style} aria-hidden="true">
      {nickname.slice(0, 1)}
    </span>
  )
}
