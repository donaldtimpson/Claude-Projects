import os, sys
sys.path.insert(0, os.path.dirname(__file__))
from pick import select_top


def test_select_top_respects_gap():
    scored = [(0, .9), (1, .8), (10, .7)]
    assert select_top(scored, 2, 5) == [(0, .9), (10, .7)]


def test_select_top_n_larger_than_input():
    scored = [(0, .9), (20, .5)]
    assert select_top(scored, 10, 5) == [(0, .9), (20, .5)]
