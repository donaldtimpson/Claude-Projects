import os, sys
sys.path.insert(0, os.path.dirname(__file__))
from pick import select_top


def test_select_top_respects_gap():
    scored = [(0, .9), (1, .8), (10, .7)]
    assert select_top(scored, 2, 5) == [(0, .9), (10, .7)]


def test_select_top_n_larger_than_input():
    scored = [(0, .9), (20, .5)]
    assert select_top(scored, 10, 5) == [(0, .9), (20, .5)]


def test_face_fraction():
    from pick import face_fraction
    assert face_fraction((960.0, 270.0, 192.0, 216.0), 1920, 1080) == [0.5, 0.25, 0.1, 0.2]


def test_scale_detection_maps_640x360_to_the_frame():
    from pick import scale_detection
    # YuNet row: box (x, y, w, h), 5 landmarks, confidence. A 1080p frame is 3x the detector input.
    r = [100.0, 50.0, 20.0, 30.0] + [10.0, 20.0] * 5 + [0.9]
    out = scale_detection(r, 1920, 1080)
    assert out[:4] == [300.0, 150.0, 60.0, 90.0]
    assert out[4:6] == [30.0, 60.0]
    assert out[14] == 0.9


def test_scale_detection_720p_is_x2():
    from pick import scale_detection
    r = [100.0, 50.0, 20.0, 30.0] + [10.0, 20.0] * 5 + [0.8]
    out = scale_detection(r, 1280, 720)
    assert out[:4] == [200.0, 100.0, 40.0, 60.0]
    assert out[12:14] == [20.0, 40.0]
    assert out[14] == 0.8
