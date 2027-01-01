#!/usr/bin/env python
"""Cut the person out of a frame: cutout.py <frame.jpg> <out.png>  (RGBA PNG, cropped to the person)."""
import os, sys

os.environ.setdefault("U2NET_HOME", os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".cache", "models", "u2net"))


def main(src, dst):
    from PIL import Image
    from rembg import new_session, remove
    img = Image.open(src).convert("RGB")
    cut = remove(img, session=new_session("u2net_human_seg"), alpha_matting=True,
                 alpha_matting_foreground_threshold=240, alpha_matting_background_threshold=15,
                 alpha_matting_erode_size=6)
    bb = cut.getchannel("A").point(lambda a: 255 if a > 30 else 0).getbbox()
    if bb is None:
        print("ERROR: no person found", file=sys.stderr); sys.exit(2)
    cut.crop(bb).save(dst)
    print(dst, bb)


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit("usage: cutout.py <frame.jpg> <out.png>")
    main(sys.argv[1], sys.argv[2])
