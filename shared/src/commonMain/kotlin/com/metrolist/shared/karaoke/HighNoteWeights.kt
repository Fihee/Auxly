package com.metrolist.shared.karaoke

// Written by scripts/karaoke-model/high_notes.py.

internal val FULL_HIGH_NOTES =
    HighNotes(
        heard = intArrayOf(93, 186, 279, 372, 426, 480, 536, 592),
        unheard = intArrayOf(592, 694, 796, 898, 1000, 1102, 1204, 1306, 1408),
        inputWeights =
            decode(
                9.830334831e-05f,
                "O/yOAyv3//zg/gkCHP8fJqr+uwKE+XAEXAdtDUMCjPxcAAkDwv+nBBQEphBt+n4Ibf/0+rD9LAXTBvz9X/03BeX7gfwl/Fr6SPjZAp7+kQODAP" +
                    "wBpAOO+3X7//sK9+D+ZgfXBNj+Dfrh+cUFrAaQ/LcE3fpa7+XqD/BsFu8ESBE1CtQAPAEY+mDp8g1mvwEXjkLC6sLe8x4hD/P45wFd9fPyLAID" +
                    "DZUANgY8AbP65+2c+7UC3xFZCAQIKwfAAOb6IwGh/a76KgHbBl4Ar/W/+7P7jg7MBA/6lvhJ/RH80QP8/wgM1wzd+WnrRful+CgGhQiA7kX/iQ" +
                    "V/91n4o/WB+CD2Su999oj45/bY+kP/UABnAUL6VAab/sT9IABEAl8G8wU8+2QJP/9zAor5YgCu9xwQ2vQr/YrzowCQBG4D1BLhCpb+6BEO9AP0" +
                    "JAkSAxr5W/7T9G8EoPkhEo0NcgiQD10Bc/xODOb/WAs8Agb/Vgdr90X2wgVj+wz7Bfkj/i/6bgZEBrANAf9N80Lzvf26HF4POBJABZwFGAY5/B" +
                    "PL2woNCm4i9zW8EN4Emf2u/tz7pvp9+WYCRfKYAu4J2wk6+wjuTO4r9uYBeQktCIEHxA0bBKoDFAU3AsEC1P9XAMH6wQTS+B4MDgIdBaruWfUZ" +
                    "9Gr/NAWJAp8UrQ417j/+2Pmv5/gQu/SM2XwHYwGLAuf/jvwyBG35k/R4A4YAzwWmAA8BaQfj+eXwygMkBJ34V/6q+/QBiAdwBrbyUwQ19xARng" +
                    "uXDV313+3X0gYQyCAn+uL9EvzzEU32HarEBjI7wCauCZ/t5Par/OkC+wV/+Lj+EQalAwXtBwb4B3UPpwNjAWX+2vd3AA4E5wIDArkDkP68/K7+" +
                    "eP9E/AcFbgLBBPcBr/VICxgGmPKk+A3+qvkmG57X/38JDH/26eLvD9v2F++BAEUBxAkQBVb+MARo/Rn5lv1kBCsAIAQQBcL/KwUt+QL3uAWpBw" +
                    "//DPyn/Rn4q/iv9pYNggx9DnwSEBEQCcUAZvpm/M3+PATF++r8SxmZ8YLpLPtF9xgKsvKc8KP51Q6xDU7+4vtsB8IF4QDWEEYO9gXdBbP8tQEH" +
                    "Bo0DgvUFAZD4Ov7N/GQBE/2p/5P2fgbF/xUAdwf8CIYD//+4+c//+gSBBVsBAQJmAx/yePu99BrtOfst+133wPCSB8IDM/8JBcj9rwmxCFABaQ" +
                    "9N/OgKVAHUA/z53QBn/Pv+YRDx+Uf8Kfor6Vv+p/2i60UIQQdTBZsZrwhl8kP8x+xX/H8LgALc/xUrMisJ4OQOKRY+/I/9bAwCBVQBD/0y+HP/" +
                    "MwF9/jYIxwCj/K3yWPs2/I4MYQnxDFQJQgWf/pj9Rf0P/3z7rvsy/xH6bffU+r8GOgrRCCz9SQJc+1r+3f8oBhcA3fq57tAGXAQs9HD6pvveAw" +
                    "/80/jt+8D7mPYCAF/6kPhG9cf9Dvk4/Vn6QgXD85PwjApF/mv/NP2/APT+Cfy6+YD6afhQAC8AoP8lDJr6P/ZJ//79QQ5PCdsAAP1P/eAOgvIh" +
                    "6TYCERzZ8pbli/SO/mX99fg9AdwErAU2AYXqJfA291kCAQYfCif15wJU+vQB4gT8Ba/8nv2w/X8NYfl1/qL4B/sRAeP5tBkAAkv1WOyj4uX1SB" +
                    "NgC5pI1iQoDfjQurtm05YOsR89917/Sv4UAiT/UP44COID4fN2AX3/aAx591L9KwHoA9H4cQtUBEz/Cfmm/Tj9a/9GCb/7Of7u/7wBaQoc+hDz" +
                    "V/d/9ScEBAh5BG8P1QXH+4DyHgZg9iD71QDL/NoEB/hR/F37qhLa/FINpRoL8YcFugjs/yQCLwDS/DP5lQTtA2T/AgUGAycCK/reAjoDLv/n+Q" +
                    "QEwPXZDcjou/YlC6gRVgn3/Hj1pP1J4XL3BVfQLMXbD/p372/Wu/0A+u4GXAM4DGH/Nf189i/zQAC/AKkLIQmmAsz5DPoN+8zv+ARk/JH/zPwm" +
                    "B4r5oA+oB6UNzP6S8lzzrQuNGOcI0gVo+zAGEgfRBRsM4AzBAgsdXQk95xTiXuGy/sED5fzqENgLSe/mAQEEmwY88QYKufHIEvoCkgbICzH5Wf" +
                    "6oAsz+3PjX/Ev2RAGQAVADyAlr+gACXBEX+TXp1/jm9GgHZA34CCYVYDJGHggHpQjqA3P7AwOmDfQNSADr/eT4FfVOBNIBdQj3AjP02QSY/RIC" +
                    "XABUAREEbgIJATwGHPx//iD9ivbNEw/6OujW+0gDDQZVEx4HyP6e/6/z+/yOB4L/pgGsBZ8HuOns+nsNFPuSBfIImQh1+v0BVv8//gP8rgDV/F" +
                    "ECMvyL/Wv44QAmBqgA3AvMDrEBIAzBAkv9PP7Z9RXnsvXz+9ILEf8NB5H+a/3v9pnzJ/ezA+kLPgI0Egzs5/9B8iMB6gBvBeIJuAUyBo7+1/yl" +
                    "+c8ATQRCAmQGZvRX/ssI1Pnq+BAAGQBY/Mj+OAok+ND6i/7q/H4BIgXx/ff3M/V/8vQDshEVD/3+b/5L/JoAifxdBL0BbvtM61/+COmA4ozwRA" +
                    "Xg5FUG3AFC+6P16vqgAMr8+e8gCP4GmQHY/zH9Bvgn8sbwTgpQBpcE6gDvADkCwQHPEGD9s/pbA2YBIwDiCMAGBfSW/lD1SP64AHH91Q5tA+7/" +
                    "XwNz9xL2vATP/8/0VQuvAUIDvQA0+8D8VPr16o7+F/mO/LMAAwISAywB3v9+85T+Y+4n+LgCBAL3+70cMfPV+NTs0AaVBtoNGAc8ACECFQBu/t" +
                    "4AGfr8+xT5RAg698wI3++VA6rvhAJ/+gj+LwbLAJwK0v5n80QHqvYtA6P89guD+moAOwMiAiEFOPjS/4sEEwK6Baj2Rw7F/vTxv/wP/9gKUQgC" +
                    "AZjzsQD2+6MCKQfOBRMQFfzO53oA2hnGBZwMlPClBdr+XvgHAUMGKAK2DiH8zfurAEb68ACYAb0DugLQBMQFlgPp/gr5//st/HEB4QGHEyAFRQ" +
                    "Lb7pn59AdFFA8NcwrWDqz9ZgJl/Grq095X/TgPVvO6Am/q0eiH9fMdu/XP9438MfyECsv8k/6+BnEEpwMTBxH97/5b+oz6efau/4b+t/ch+A4A" +
                    "Gvds9qIFm+MgAIv7VgZPDBkdtwyi9zcBi/hX+BcCwgX2BSsCsvE04ysCDP7M/7/pvOOfALkEqwdM9a/3d/zaATIIov/a/JH4eAULAboG5gaGCG" +
                    "bxcQO9/aj76Pue+JP8WPnF9Pr1/vUXBFgAoPWr9CELvQPlAV/4dP0VC9z7qvh3GWtAszQzHbtAiSc5Epn6oABrBvz53ALlAqD/SQAz9A//uAL5" +
                    "AFgGIPtKBaICy/u4+rv6Vf99+jT+fP7DFDYDsA9L+7X/dAL3DjkAf+2oBGsF6/77BhsBJQL/FJgV2v+jGD3/tPys+/kFN/x3+Sn6bvaDCXj+jA" +
                    "MLC9Pw7vk6/hYFW/w2/Vr4H/5cBgIHUgueAMf5dvdVA1390P7y+uQBL/VGAacBMRgl/IH5IPzJ85v/DfcBBq8w8xH790wi0Q0nA+Dg6t96HjMF" +
                    "Bf7J9oX3sPb/9q35HwvaAJv7L/h+8DD/eACM9pv3wgllAZf9ZQCGAAr3twwN/QATHQJsAG8GKQgr+m33yPQ1AuwA9QtCBCsKpBip9wztGxCb+z" +
                    "UYMP4V9CUO2QT1A7X2P/mIANn4dwrV/OEBd/xJApT/bwLv+zsAFRfT+/sIoAM4Ba0EJ/sk8x0Inv5I/pABWgN7A7D7Ku/jAbH7xAwjBqcAT/ze" +
                    "7jX3mANo6s37+w37FYccbP31/C3/Yf4TA00Egf8N8vb/4fvAA1T81QNX/QP2eQBNEYoAogDA+Wv8D/7C/R0FxwCg9ZD2GPeVAmAX8QSiALEAtP" +
                    "hHA2j/kf77+SIEEfap9hAGDw0v+Ib58fyQ+av1u/Wj/cT3wf8Q+J3xLwXQ7f/7/ve//Uj99fpX/w==",
            ),
        inputOffsets =
            decode(
                2.541524736e-04f,
                "Xzfh8QMG5CmJ+xVBhwAdFl8ypBfrz2IGehAQ5psR+RC1Lgz0cf6XFbEbVycN69wm1OmsDAGAjP+E6HAciR2R9g==",
            ),
        outputWeights =
            decode(
                3.190332654e-05f,
                "9OcgKYbuOyS0Oh7/Ehax8HXVIOzaw7XpH9zBU/jfycI+NmrsU+xb3a8ETAe6yKnSGcVy450pl+8rMGzeD9ay7IrngUShBcbyQ0QB30cmz0Uz3t" +
                    "38p8YG8L/orUyN3/Lwyzhv36rk9fOyAAjjt8obwIDN5Nw7LfLjGgqJz6PTedXZ5DU9iOXj3+xAJNDnJTAER/LL4b3M1gfM7T9Mdd1BQ5895c8L" +
                    "0rLeVf4366/cNdgVt+/YEDdP7GDZmeZd9BXbfeeKSijoENChRMDZ7mqV8+HyBOtkxdvzuO54PYrJrUPOMQK/Acm84yLpbtob15n2sa/x6f82Bf" +
                    "FC8sP0Feqq3A34dVNL2/bUSUrO4P9/+eMAAErl+66R2J4ZkDTkyCMcOCFfwT7rht+w12LZReDy5Jip6tcLNcTsPd8m6YD+9+7f59pBHt9K27xM" +
                    "Bd+Nb032Av2v9PG7D+BcHgctUcNC+xcYbNV03+3R0+cJ24TY0eVhwH3bjjqz5qHeu+h9DUXfcO+5Pd7YMNx2TH7IEFEA+VsCQenHwT/p/OwSP/" +
                    "nJeuVnDt/P0PP86e/yw+mf26HXMNMl27oyjOyuzUjyvB4r2azzvkNs4O/c9kyazotC3fhTBnfyR8Zi/uLeFD70z83MwfoZ1KHp6vIv1ovYSdeB" +
                    "6LPq7uH8Kcjm/NOw8DoXmt8=",
            ),
        outputOffsets =
            decode(
                5.858364215e-06f,
                "DqDmpwGAc7qDA+CmFrdR6w==",
            ),
    )

internal val LIGHT_HIGH_NOTES =
    HighNotes(
        heard = intArrayOf(93, 186, 279, 372, 426),
        unheard = intArrayOf(426, 508, 592, 694, 796, 898, 1000, 1102, 1204, 1306, 1408),
        inputWeights =
            decode(
                5.653969961e-05f,
                "OgnbA670bfgOEEzrvgODEOfrJAUkBcr+HfkD+cr5UACP+XYAjeqRw/Pelvz3+z/8Hur+BEgMIs5rzRPYW+3M/R7uqvXh7k31efe5BoTAntGD7U" +
                    "v/CgB99G/7NPNX/ajutg6EK3oIfAr5GPAH1QIy6Of6OQdQ7GP6r+vM4g3PI/KXC9z9k/nvA2QGVAVlBCTNMMxVEMojjxVYAL7/rgp1DfX8bhgo" +
                    "BBT+BwQn887lXvTgBDbcdt1iBy0CU/BP6gTzVvuYCOPyfO0fLzD48PfFA//uMAuZAkv54/8r/6T+DweU8g0TDD7pCLHwdgAN/KQWGQOh8pbyLP" +
                    "2N43DyqAjKA/4GJwGUAa0Exfnl/TICGPbu+T32FvcICxQKfwGmBNH70fZf+LjvGPRvAibmdB5dCm0DIQ70F/H/GQ2zBXkC7/8Q5gfss7ScvF/d" +
                    "gA+m6DInz8fl/gT8YeMKELn//fFC+C8EOPRFEQz1kg3NDMTyZv4aAr4O4PRJA2TpAQFREID88QBHAJ/sQP9CHTn8w+p75gsCj/LDsZrv498+Jf" +
                    "wBnP1QBtDmQEKd33nzqOhqKwkwFvxBKu0lU/Hr+acFhfJk84D96vPb3ZUQyhAwCr/tEf4/8hUBu/h8/BX6rQJiAnD+hAnHEuwVNP5+ArsE+STu" +
                    "DAMEBfPx/v7my/Sc+8EEsv+a8OMU08lBGWr+UhB48/wDSBeRGhoNwxT6GGr8q/8N/vDxUPkL/hEEYA0bCrDya/CGC1zzAQAdCywCQgeb89cALO" +
                    "a25W0FdBF5+mkOIf1U45kO2fjnGu8huhoZGKcBTgZ/EubvNNVuvHMuDCoozQop0FoZ6fLd3xYy7J/4LP+9+B/56Aqr+UL5ug6FFCgPMgkD7UDp" +
                    "Ku3U264H+w9+B2Mcyfs1FbISEA296of4IRt3FkQMLQlY/Wny5PT6/SUCHwyG/f0jyc96JT3v5/i2FnwmbQBhF5ILUQxwIYMUuxVd+ooNgf/2+V" +
                    "YaG/S9+wETjQNJDzrz1QtGApgdeAkqCAARXA82DLYR+gkJEYEIvPc4AmfbIfM8Bdr2EgOo83X2GQkDBbMPkyJ0+LEbWNSaG2EkQOuNBcTl8dnV" +
                    "DCQPXQC1BaH5ffOL+ooHxvKy8CDn3wC0Bv73yQpy8/4AJgoG7Ufx/A2D/14Epu2XNqkPqwBHBnHPefzeBvABRAB6/zEA1QSL9aH1XT/fNTQTDA" +
                    "9h1twJxfzs8griP/K14BLwUgVU+Ab5sAZRBRcBzPx9BPjeV/drBh/76/wq+qf5ugOJ9cQHB+k6C2oIoA4d8eQUZCAaErL77+ul8hLq9Als7+8K" +
                    "zgEl90EQ4Vt3N6r2ChavD3Iik/x024n8afy5D8gSPAy2BnkCSvFJC/sKnALwB0Hlo+zUDRD4RhCRAWUP8ABiCon58hhK8m8b3g+T6Kj6SuqLAy" +
                    "Hj6/cJ/wP5Z/N79AQBgv+j/8kT0vvaBwLZhhM49HfqPh4wE+0fnvLxBhL7zAs+Amv1QfL+9PUEP+lp+mPvnvj5/qAARBTo+QIBIvZE6eHp1PPJ" +
                    "6wQMoA/99bcN6/w1AxkDFO5lCxUd0BLyC8D2/PnbB00K5emc+pYrdmOZF1kCHtLdt0C4A+R73Mj8qBX8COH8XgJ1/y3kMv+X7dsH0gFb9dnrCf" +
                    "528CbvEAqsB8/2wfWO+fwJZvXCCXnN5h7RFmITRxAN+WPmuO418w37LR+eDGkcW93u9tj1OAcu2uE9u9XPFREjtP5QIHQJZQLS9r0W7Apj+OH7" +
                    "iuzN9LYR7fs0+wMIFu90Bib60RP194L8jhJcAcAIrAoS9hz38w0n/JgZ2Ncq8SQBeAISDCgEAv0JAvQDbtb5vikMoCsiKNwSkfiv+k0EtA6WFy" +
                    "fvD+JiA2f+VP+cBVcK1vLsC+rzKdBd2qrwjx2eDGUF8Pd08Ub2+/vA/DYHYQJEAI/+aPr+/TP5//46BMT8J/JP7XT51RYsBfoehsqbw6UAuPh0" +
                    "HVAXSdim8ZQg09gL+0MS3/H45PcKAP+5FioSHhPDN9z4yAEN/0QTFQrHEDgK6f9t+Bbx5/Rd/sTv9enyIOParPoD9aobvwtKEQH4FPxQBVsACA" +
                    "Ak7WT0+VGuDDz1afkw/t0EHvGA8xnpo9q+BUX7qgaz+L0DKvorC6TyuvyoBmAQxPjKC0QOffsBCFoBTvIp/jf71uhpCKjqvu9vMPnrMCfsCKUQ" +
                    "Qg93CPjsMgG8AMQJJwJr9dP7lf0Z/Vr3pxcW7Q8Doer3FsQB9v4tEbAC1w5O/BYF5v6hA/H8vfZ+AT8MFPdcDOcMWwUKAHcACgpCBOL7lvws5h" +
                    "72nOWRFIP9hvNvCUbsN/RM+sf0RQx2+m32nwHw8nP8qhNu/Gvkow93AUAQ9ObOBxP7ySrZJa4ykwmYAnjpBvPSFC4HHBiYJUX+Mfy2B4gMjghr" +
                    "A1D4Ye9C+BgAixmVBWYPawklAg7q6fk+EuwEpPjd/NP5KwQ/6+YL6QmrD98bYDjj7YrVSexGHBsE2wqjBf4a0uWm9o7r2fEQABACL/+D8f/1sP" +
                    "w78Z39LPrk9yv4BBMAB4gSSAl+/Uj8U+Sh/fbzoetdBfrVBiJuEGYaKRL9+B7q7Psd/p/6Rg+cCV0Ygd7d+tjzd+J7B8YVvty69wn8owBK6H4F" +
                    "Vf7o+aILmvYrBLL3JQSzBoAOvAlUB+z9Ee7w/UUDUw7KAwv/gfmRC5P65e2uLq7aTRApEQMayQJG+E/8ngKR9hP7hwcG99H5bEe/BoDnaBEf/C" +
                    "cBYfZd8svuvwL63wzx2/KiBnX5qgyj/LP4uQweAvntsQFF+uYJ7frq/OkBkwur+g4FZCWm1qz8gwL3Ai8VYvXl+pvXK+omDbAMuii7/X/8JfQy" +
                    "697l2CoQ0hflgwO4Fyb8rewH7WsBhu2K9RPo/AOsA3YReQuz+TX1TvXV7f78xhArBEEDsgBD9TL8ev64+nQAafQaCc79nPoO/8sQ5+Oj1kD/jF" +
                    "MMIqbvTeY57Z7tjPX+Eh0CBdw9YLExefENv1H6iyb23PbmYyILAqMFDAPdC7Txb/lY8Dr2hQrwC8TitfIT+Jgahid8BJf8pwKJDKH7GQIn+wsH" +
                    "wgSsCWr3PAHxDZoiIMQTr/7+sSYHO84cCgAQ/Crn5PTh2gGAV+J1OtpajBwjRGr0WLDPCoXzd/y4Am8B7gDGBIn6/Qqt8xfcet+ABBsfSQv3EN" +
                    "0NY/+BA3T0BAaGFEwVHP6h71z6a/xjGJX6mQNdB0DshAXE8a4BCAZ0Ctcl3ckQIcz7RvwsHib2d+iGIaX5Ct9sD5v8pwhuBUTx+PJOAM4BVwBX" +
                    "BIX8zu7L7UcI7Qmr8RD/jP72+nH0PfUhAlEFSQpCCn0MogJ06Bnv1RHZG0ogFutG9DbzfvmZGaoAkh02P/tkPFjxMXcvDArvGJoGb+DC+dL7qQ" +
                    "v0EV79wxC9+OAGSA/A+Zn/mxAn7xv2hA/IBrP4ugQLBhv+8vxhATTzTu19FZDnxhSLEpYMgxSA/hjvwfZWAFkK9AfhBRwKAu0SACXPneCzHKzx" +
                    "QdU98eLn3+Ax5+P+7vt/7tj6yfgc+4r49AwyDYTVyPK9CU8DYfgaE6r6GgKB8p3lkPJh+Gz6GOhHBtLxkQsNE2EIGQuB9cz7ovSc94wBqw7KCn" +
                    "oZorq67ebZEgK+Cgr9TMx2J4f3vw1d2Gr8fgf8/s4NVAQ48kQDxAYy8DL8egR+Cb0Fm/NeATMDRA/b+BcLfA5JB/L/pfLhDRXv0/dr/wP6BQRs" +
                    "+dX0UQSm+O8G+fsM91P1TSqNHJrhZvEfEBXucvOE5VfjjMdwFNn1ufbP7P/n3PKc+iLyeOvA7OTNvOn481Tuk/MD9YD7NvAc3czf7fq574QGeg" +
                    "CT3m8eJgVW8Iftg9bDDOwrViDMEWsFE/pBCo3urOLarVT6dhneyM8B02BD9FALBEwCFlr7BPzVAFoDuxSTCmTz2/hc/qYomCh4ChEBjenE1kb2" +
                    "WAT9BJH7wPdGAIUFswV18C7jKxljKuCq/bHjNqY07O9jALjj8vDJ/4AVaNLx2pchFnagOQ7yd9ta4/74nQawG+b/bfrQ/x0FUOa6+bkEn/5UBI" +
                    "fo6+TIHBAPngiiGSAN+PU6/Ojv",
            ),
        inputOffsets =
            decode(
                2.057661699e-04f,
                "6AcR2wH3hhwBgKQgOyJ1UPsfOuejBHEETDQNIKAYijHl1v0Ita5UR3AVTvNa2mjoRxNYTr3KkTLTIuvy5/4a7A==",
            ),
        outputWeights =
            decode(
                3.776825478e-05f,
                "V+TGJKbXwNYBMhOveTCp5WUAFcUNBlPsPBMi+mfmoRuBBKTepNIrAfDm3vgj4YI0yS085LMpz+9s1C8KVwt86FXkQytu643eWBuq5FI52e438Q" +
                    "H5s9vK7nwVNsS4t3b0rvex3jfh9OLZ4WrJ4M0fWXMtCAtEL5T34/RKB4ocFhl09GcuKeSr2hsT0ukyPgbjfQkV9HXXF+QNJD3C5dTy9Znlyu4n" +
                    "5YHjTd3z2avN+VQ5JE/35C5E7lL0VOioMMZV0vD5ME/mh+l6G3jgxi+85CTdSe5Y4u7nqDIoswDyP+pK2a3ra90M5OzfQOeOzh5ADlFX8gQ1UO" +
                    "hu+dfnZDzgaILsoihH6VrkHiZu1dwwSefN73rStugeySAfwbo+DdDdDOq84irr/+sk6YvxL+AbPtNxuua0Kfzx9u038ZxCaEws8BUbpvpE8+Aw" +
                    "BulCNJ7vEe5440nfXNsAHmTO9xCvzDLsdeTP40bgX9vK2sTRJkL/fwHctybH7r3smOjIQO1BMvNVGiv2jO7fN6T7pT087bfd4efm0xXjBAgPzf" +
                    "QMMMvL4x3omeX26cTonuOsx8E6OXZv2ywhoOgZ65Hr1EusKzj9KR9p65z1nDEJ9kA93uig1bfl89Zn5qz/W75e/QLDpNwG9Wzt5fAD5p/uU8qq" +
                    "KZxk9OuXJq3kq+kj5E1JTy+y+kklPvHM/fcl6v9oNSDiYM5n3KXTvebaCGDQ7Qgcxzri5PZV66XxrNT+9rfT3SlrSRfkUCSE397rFtwKTTg2Jg" +
                    "IRILzw8/fGFdH+9TSq6YjQPeNr0UTuIf8+1BUOacJl3Z3xCPfA6Wzh6/iq1wgtXTx03/kgNeBS70vbqUuyNQ==",
            ),
        outputOffsets =
            decode(
                8.407764760e-06f,
                "AYCeov2wdMVA5fy5Oqqmr4KnuJ8=",
            ),
    )
