import { useEffect, useRef } from "react";

interface Props { base: string; }

function Phone({ img, alt, className }: { img: string; alt: string; className?: string }) {
  return (
    <div className={"phone " + (className ?? "")}>
      <span className="side-btn power" />
      <span className="side-btn vol" />
      <span className="side-btn left" />
      <div className="phone-screen">
        <img src={img} alt={alt} />
      </div>
    </div>
  );
}

export default function HeroPhones({ base }: Props) {
  const tiltRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const el = tiltRef.current;
    if (!el) return;
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    let raf = 0;
    const onMove = (e: PointerEvent) => {
      cancelAnimationFrame(raf);
      raf = requestAnimationFrame(() => {
        const r = el.getBoundingClientRect();
        const x = Math.max(-0.5, Math.min(0.5, (e.clientX - r.left) / Math.max(r.width, 1) - 0.5));
        const y = Math.max(-0.5, Math.min(0.5, (e.clientY - r.top) / Math.max(r.height, 1) - 0.5));
        el.style.transform =
          "rotateY(" + (x * 7).toFixed(2) + "deg) rotateX(" + (-y * 6).toFixed(2) + "deg)";
      });
    };
    const onLeave = () => {
      el.style.transform = "rotateY(0deg) rotateX(0deg)";
    };
    window.addEventListener("pointermove", onMove);
    el.addEventListener("pointerleave", onLeave);
    return () => {
      window.removeEventListener("pointermove", onMove);
      el.removeEventListener("pointerleave", onLeave);
      cancelAnimationFrame(raf);
    };
  }, []);

  return (
    <div className="hero-phones" aria-label="Somnia screenshots in phone frames">
      <div className="phone-tilt" ref={tiltRef}>
        <Phone className="phone--back-left" img={base + "screenshots/mix.webp"} alt="" />
        <Phone className="phone--back-right" img={base + "screenshots/add-sound.webp"} alt="" />
        <Phone
          className="phone--front"
          img={base + "screenshots/presets.webp"}
          alt="Somnia presets screen with saved mixes that can be tagged and pinned"
        />
      </div>
      <div className="float-chip chip-a">
        <span className="dot" />
        <span>
          36 synthesized sounds
          <small>6 categories · generated on-device</small>
        </span>
      </div>
      <div className="float-chip chip-b">
        <span className="dot" />
        <span>
          Built in Kotlin
          <small>Jetpack Compose · Material 3</small>
        </span>
      </div>
    </div>
  );
}