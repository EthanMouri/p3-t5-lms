// Development seed data: bounded-size part of the original Project 2 dataset.
(() => {
    const contentDatabase = db.getSiblingDB("content_db");
    const utcDay = new Date();
    utcDay.setUTCHours(0, 0, 0, 0);
    function dateDaysAgo(days, hour = 12, minute = 0) {
        const date = new Date(utcDay.getTime() - days * 86400000);
        date.setUTCHours(hour, minute, 0, 0);
        return date;
    }
    const documents = [
{
      "_id": "6033e7bc-3666-5823-9880-dcf6f87ba22e",
      "schema_version": NumberInt(1),
      "class_id": NumberInt(25),
      "module_id": "680930eb-c098-5a6b-89ad-627f7a36e631",
      "version": NumberInt(2),
      "draft": {
        "name": "Final presentation: Connections and review",
        "learningObjectives": [
          "Explain final presentation within building a photo story.",
          "Work through the stated example and justify the result.",
          "Identify and avoid this misconception: A strong series is not simply every technically sharp image from a session."
        ],
        "description": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 2
              },
              "content": [
                {
                  "type": "text",
                  "text": "Final presentation"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Connect this idea to the earlier parts of the module. Use both the example and the caution to test the connection. If two explanations seem inconsistent, identify the assumptions or definitions each one uses."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Your focus: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "Use final presentation to review the module: write a short explanation, check it against the worked example, and revise unclear claims."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Building a Photo Story: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "A photo story uses relationships between images to develop an idea. Establishing views, details, actions, and portraits can provide variety when each contributes something distinct. Sequence creates expectations and connections; repeated images should add meaning rather than fill space. Captions supply verified context, and credits acknowledge sources and collaborators. Review the complete series for gaps, redundancy, consistency, and the dignity of people shown."
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Worked reasoning"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "blockquote",
              "content": [
                {
                  "type": "paragraph",
                  "content": [
                    {
                      "type": "text",
                      "text": "Watch for this mistake: ",
                      "marks": [
                        {
                          "type": "bold"
                        }
                      ]
                    },
                    {
                      "type": "text",
                      "text": "A strong series is not simply every technically sharp image from a session."
                    }
                  ]
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Check your understanding"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "What is a useful reason to remove an otherwise sharp photograph from a series?"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Answer: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "It repeats information without adding meaning."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "The answer should follow from the explanation and the given conditions. If you chose another option, locate the definition or relationship that distinguishes it, then work through the example again before moving on."
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "A reliable approach"
                }
              ]
            },
            {
              "type": "orderedList",
              "content": [
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Describe the specific written, audible, or visible details first."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Connect the detail to the stated musical or historical context."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Support an interpretation with evidence and identify what remains uncertain."
                        }
                      ]
                    }
                  ]
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "For the question above, cross out this incorrect choice: "
                },
                {
                  "type": "text",
                  "text": "It has a different filename",
                  "marks": [
                    {
                      "type": "strike"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": " Then explain why the stated answer fits the given conditions."
                }
              ]
            },
            {
              "type": "horizontalRule"
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Optional further reading",
                  "marks": [
                    {
                      "type": "link",
                      "attrs": {
                        "href": "https://www.adobe.com/creativecloud/photography/discover.html",
                        "target": "_blank",
                        "rel": "noopener noreferrer"
                      }
                    }
                  ]
                }
              ]
            }
          ]
        },
        "realWorldExample": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Putting the idea to work"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "The important part is the relationship between the given information and the conclusion. Change one stated condition, predict what would change, and explain which part of the reasoning would need to be repeated."
                }
              ]
            }
          ]
        },
        "implementation": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "A clear implementation or application"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "orderedList",
              "content": [
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Describe the specific written, audible, or visible details first."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Connect the detail to the stated musical or historical context."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Support an interpretation with evidence and identify what remains uncertain."
                        }
                      ]
                    }
                  ]
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Check the conclusion: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "It repeats information without adding meaning."
                }
              ]
            }
          ]
        }
      },
      "published": {
        "name": "Final presentation: Connections and review",
        "learningObjectives": [
          "Explain final presentation within building a photo story.",
          "Work through the stated example and justify the result.",
          "Identify and avoid this misconception: A strong series is not simply every technically sharp image from a session."
        ],
        "description": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 2
              },
              "content": [
                {
                  "type": "text",
                  "text": "Final presentation"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Connect this idea to the earlier parts of the module. Use both the example and the caution to test the connection. If two explanations seem inconsistent, identify the assumptions or definitions each one uses."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Your focus: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "Use final presentation to review the module: write a short explanation, check it against the worked example, and revise unclear claims."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Building a Photo Story: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "A photo story uses relationships between images to develop an idea. Establishing views, details, actions, and portraits can provide variety when each contributes something distinct. Sequence creates expectations and connections; repeated images should add meaning rather than fill space. Captions supply verified context, and credits acknowledge sources and collaborators. Review the complete series for gaps, redundancy, consistency, and the dignity of people shown."
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Worked reasoning"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "blockquote",
              "content": [
                {
                  "type": "paragraph",
                  "content": [
                    {
                      "type": "text",
                      "text": "Watch for this mistake: ",
                      "marks": [
                        {
                          "type": "bold"
                        }
                      ]
                    },
                    {
                      "type": "text",
                      "text": "A strong series is not simply every technically sharp image from a session."
                    }
                  ]
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Check your understanding"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "What is a useful reason to remove an otherwise sharp photograph from a series?"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Answer: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "It repeats information without adding meaning."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "The answer should follow from the explanation and the given conditions. If you chose another option, locate the definition or relationship that distinguishes it, then work through the example again before moving on."
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "A reliable approach"
                }
              ]
            },
            {
              "type": "orderedList",
              "content": [
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Describe the specific written, audible, or visible details first."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Connect the detail to the stated musical or historical context."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Support an interpretation with evidence and identify what remains uncertain."
                        }
                      ]
                    }
                  ]
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "For the question above, cross out this incorrect choice: "
                },
                {
                  "type": "text",
                  "text": "It has a different filename",
                  "marks": [
                    {
                      "type": "strike"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": " Then explain why the stated answer fits the given conditions."
                }
              ]
            },
            {
              "type": "horizontalRule"
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Optional further reading",
                  "marks": [
                    {
                      "type": "link",
                      "attrs": {
                        "href": "https://www.adobe.com/creativecloud/photography/discover.html",
                        "target": "_blank",
                        "rel": "noopener noreferrer"
                      }
                    }
                  ]
                }
              ]
            }
          ]
        },
        "realWorldExample": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Putting the idea to work"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "The important part is the relationship between the given information and the conclusion. Change one stated condition, predict what would change, and explain which part of the reasoning would need to be repeated."
                }
              ]
            }
          ]
        },
        "implementation": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "A clear implementation or application"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "orderedList",
              "content": [
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Describe the specific written, audible, or visible details first."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Connect the detail to the stated musical or historical context."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Support an interpretation with evidence and identify what remains uncertain."
                        }
                      ]
                    }
                  ]
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Check the conclusion: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "It repeats information without adding meaning."
                }
              ]
            }
          ]
        }
      },
      "created_at": dateDaysAgo(71, 12, 0),
      "created_by": NumberInt(25),
      "modified_at": dateDaysAgo(13, 12, 0),
      "modified_by": NumberInt(25)
    },
{
      "_id": "7c3f9cee-215d-5ab8-a373-da7979182139",
      "schema_version": NumberInt(1),
      "class_id": NumberInt(25),
      "module_id": "680930eb-c098-5a6b-89ad-627f7a36e631",
      "version": NumberInt(3),
      "draft": {
        "name": "Integrated workshop: Workshop extension",
        "learningObjectives": [
          "Explain integrated workshop within building a photo story.",
          "Work through the stated example and justify the result.",
          "Identify and avoid this misconception: A strong series is not simply every technically sharp image from a session."
        ],
        "description": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 2
              },
              "content": [
                {
                  "type": "text",
                  "text": "Integrated workshop"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Combine the explanation with a fresh written solution or annotated example. Make the reasoning clear enough that another learner can reproduce the result without guessing what an omitted step means."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Your focus: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "Define integrated workshop in your own words and connect it to the example below."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Building a Photo Story: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "A photo story uses relationships between images to develop an idea. Establishing views, details, actions, and portraits can provide variety when each contributes something distinct. Sequence creates expectations and connections; repeated images should add meaning rather than fill space. Captions supply verified context, and credits acknowledge sources and collaborators. Review the complete series for gaps, redundancy, consistency, and the dignity of people shown."
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Worked reasoning"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "blockquote",
              "content": [
                {
                  "type": "paragraph",
                  "content": [
                    {
                      "type": "text",
                      "text": "Watch for this mistake: ",
                      "marks": [
                        {
                          "type": "bold"
                        }
                      ]
                    },
                    {
                      "type": "text",
                      "text": "A strong series is not simply every technically sharp image from a session."
                    }
                  ]
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Check your understanding"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "What is a useful reason to remove an otherwise sharp photograph from a series?"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Answer: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "It repeats information without adding meaning."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "The answer should follow from the explanation and the given conditions. If you chose another option, locate the definition or relationship that distinguishes it, then work through the example again before moving on."
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "A reliable approach"
                }
              ]
            },
            {
              "type": "bulletList",
              "content": [
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Describe the specific written, audible, or visible details first."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Connect the detail to the stated musical or historical context."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Support an interpretation with evidence and identify what remains uncertain."
                        }
                      ]
                    }
                  ]
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Compare the choices"
                }
              ]
            },
            {
              "type": "table",
              "content": [
                {
                  "type": "tableRow",
                  "content": [
                    {
                      "type": "tableHeader",
                      "attrs": {
                        "colspan": 1,
                        "rowspan": 1,
                        "colwidth": null
                      },
                      "content": [
                        {
                          "type": "paragraph",
                          "content": [
                            {
                              "type": "text",
                              "text": "Candidate"
                            }
                          ]
                        }
                      ]
                    },
                    {
                      "type": "tableHeader",
                      "attrs": {
                        "colspan": 1,
                        "rowspan": 1,
                        "colwidth": null
                      },
                      "content": [
                        {
                          "type": "paragraph",
                          "content": [
                            {
                              "type": "text",
                              "text": "How to evaluate it"
                            }
                          ]
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "tableRow",
                  "content": [
                    {
                      "type": "tableCell",
                      "attrs": {
                        "colspan": 1,
                        "rowspan": 1,
                        "colwidth": null
                      },
                      "content": [
                        {
                          "type": "paragraph",
                          "content": [
                            {
                              "type": "text",
                              "text": "It repeats information without adding meaning."
                            }
                          ]
                        }
                      ]
                    },
                    {
                      "type": "tableCell",
                      "attrs": {
                        "colspan": 1,
                        "rowspan": 1,
                        "colwidth": null
                      },
                      "content": [
                        {
                          "type": "paragraph",
                          "content": [
                            {
                              "type": "text",
                              "text": "Consistent with the stated definition or worked result."
                            }
                          ]
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "tableRow",
                  "content": [
                    {
                      "type": "tableCell",
                      "attrs": {
                        "colspan": 1,
                        "rowspan": 1,
                        "colwidth": null
                      },
                      "content": [
                        {
                          "type": "paragraph",
                          "content": [
                            {
                              "type": "text",
                              "text": "It has a different filename"
                            }
                          ]
                        }
                      ]
                    },
                    {
                      "type": "tableCell",
                      "attrs": {
                        "colspan": 1,
                        "rowspan": 1,
                        "colwidth": null
                      },
                      "content": [
                        {
                          "type": "paragraph",
                          "content": [
                            {
                              "type": "text",
                              "text": "Does not satisfy the stated question; check the explanation and caution above."
                            }
                          ]
                        }
                      ]
                    }
                  ]
                }
              ]
            },
            {
              "type": "horizontalRule"
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Optional further reading",
                  "marks": [
                    {
                      "type": "link",
                      "attrs": {
                        "href": "https://www.adobe.com/creativecloud/photography/discover.html",
                        "target": "_blank",
                        "rel": "noopener noreferrer"
                      }
                    }
                  ]
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Instructor draft: add a second annotated example in the next workshop."
                }
              ]
            }
          ]
        },
        "realWorldExample": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Putting the idea to work"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "The important part is the relationship between the given information and the conclusion. Change one stated condition, predict what would change, and explain which part of the reasoning would need to be repeated."
                }
              ]
            }
          ]
        },
        "implementation": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "A clear implementation or application"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "orderedList",
              "content": [
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Describe the specific written, audible, or visible details first."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Connect the detail to the stated musical or historical context."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Support an interpretation with evidence and identify what remains uncertain."
                        }
                      ]
                    }
                  ]
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Check the conclusion: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "It repeats information without adding meaning."
                }
              ]
            }
          ]
        },
        "practiceActivity": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Try it yourself"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "What is a useful reason to remove an otherwise sharp photograph from a series?"
                }
              ]
            },
            {
              "type": "bulletList",
              "content": [
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "It repeats information without adding meaning."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Technical sharpness makes selection unnecessary"
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Every series must contain only one image"
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "It has a different filename"
                        }
                      ]
                    }
                  ]
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Write a short justification for your choice. Refer to the quantities, definition, or evidence in the explanation rather than simply naming an answer."
                }
              ]
            }
          ]
        },
        "practiceSolution": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Solution and justification"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "It repeats information without adding meaning.",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Why the caution matters: ",
                  "marks": [
                    {
                      "type": "italic"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "A strong series is not simply every technically sharp image from a session."
                }
              ]
            }
          ]
        },
        "practiceQuestions": [
          {
            "id": "a845e3bb-3df4-51dc-afc4-0720ee9f7bf2",
            "prompt": "What is a useful reason to remove an otherwise sharp photograph from a series?",
            "options": [
              {
                "id": "7c8c1c8b-3afd-58c8-b864-8d4791baa30a",
                "text": "It repeats information without adding meaning."
              },
              {
                "id": "12a02463-718b-5f09-bdf9-3a0fae6859c7",
                "text": "Technical sharpness makes selection unnecessary"
              },
              {
                "id": "cba833d4-5399-52d5-8e53-d54bd9156c18",
                "text": "Every series must contain only one image"
              },
              {
                "id": "9f777655-5fbe-5e34-8392-db94a30c0f9b",
                "text": "It has a different filename"
              }
            ],
            "correctOptionId": "7c8c1c8b-3afd-58c8-b864-8d4791baa30a"
          },
          {
            "id": "6271fa17-3b3e-57ec-bd5f-cbcf69252d67",
            "prompt": "Is this caution consistent with the explanation? A strong series is not simply every technically sharp image from a session.",
            "options": [
              {
                "id": "04993643-0370-5236-a9bd-a723704d2f33",
                "text": "Yes."
              },
              {
                "id": "b4fbdb32-4fab-5c56-b4ff-8e41d66914ba",
                "text": "No."
              }
            ],
            "correctOptionId": "04993643-0370-5236-a9bd-a723704d2f33"
          },
          {
            "id": "0c78824a-4539-5f70-b8c9-363c68d0f6f1",
            "prompt": "Which statement about this worked example is correct?",
            "options": [
              {
                "id": "b5797a35-d914-5cbd-8441-8bf7b0114ec1",
                "text": "The example proves that its assumptions never matter."
              },
              {
                "id": "f5c327c1-e746-5615-a163-aa30f9495aca",
                "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
              },
              {
                "id": "cf1ebf49-e975-5059-b347-b0f07c1e4405",
                "text": "The result stays valid even when the stated conditions are contradicted."
              }
            ],
            "correctOptionId": "f5c327c1-e746-5615-a163-aa30f9495aca"
          }
        ]
      },
      "published": {
        "name": "Integrated workshop: Workshop extension",
        "learningObjectives": [
          "Explain integrated workshop within building a photo story.",
          "Work through the stated example and justify the result.",
          "Identify and avoid this misconception: A strong series is not simply every technically sharp image from a session."
        ],
        "description": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 2
              },
              "content": [
                {
                  "type": "text",
                  "text": "Integrated workshop"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Combine the explanation with a fresh written solution or annotated example. Make the reasoning clear enough that another learner can reproduce the result without guessing what an omitted step means."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Your focus: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "Define integrated workshop in your own words and connect it to the example below."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Building a Photo Story: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "A photo story uses relationships between images to develop an idea. Establishing views, details, actions, and portraits can provide variety when each contributes something distinct. Sequence creates expectations and connections; repeated images should add meaning rather than fill space. Captions supply verified context, and credits acknowledge sources and collaborators. Review the complete series for gaps, redundancy, consistency, and the dignity of people shown."
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Worked reasoning"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "blockquote",
              "content": [
                {
                  "type": "paragraph",
                  "content": [
                    {
                      "type": "text",
                      "text": "Watch for this mistake: ",
                      "marks": [
                        {
                          "type": "bold"
                        }
                      ]
                    },
                    {
                      "type": "text",
                      "text": "A strong series is not simply every technically sharp image from a session."
                    }
                  ]
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Check your understanding"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "What is a useful reason to remove an otherwise sharp photograph from a series?"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Answer: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "It repeats information without adding meaning."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "The answer should follow from the explanation and the given conditions. If you chose another option, locate the definition or relationship that distinguishes it, then work through the example again before moving on."
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "A reliable approach"
                }
              ]
            },
            {
              "type": "bulletList",
              "content": [
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Describe the specific written, audible, or visible details first."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Connect the detail to the stated musical or historical context."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Support an interpretation with evidence and identify what remains uncertain."
                        }
                      ]
                    }
                  ]
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Compare the choices"
                }
              ]
            },
            {
              "type": "table",
              "content": [
                {
                  "type": "tableRow",
                  "content": [
                    {
                      "type": "tableHeader",
                      "attrs": {
                        "colspan": 1,
                        "rowspan": 1,
                        "colwidth": null
                      },
                      "content": [
                        {
                          "type": "paragraph",
                          "content": [
                            {
                              "type": "text",
                              "text": "Candidate"
                            }
                          ]
                        }
                      ]
                    },
                    {
                      "type": "tableHeader",
                      "attrs": {
                        "colspan": 1,
                        "rowspan": 1,
                        "colwidth": null
                      },
                      "content": [
                        {
                          "type": "paragraph",
                          "content": [
                            {
                              "type": "text",
                              "text": "How to evaluate it"
                            }
                          ]
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "tableRow",
                  "content": [
                    {
                      "type": "tableCell",
                      "attrs": {
                        "colspan": 1,
                        "rowspan": 1,
                        "colwidth": null
                      },
                      "content": [
                        {
                          "type": "paragraph",
                          "content": [
                            {
                              "type": "text",
                              "text": "It repeats information without adding meaning."
                            }
                          ]
                        }
                      ]
                    },
                    {
                      "type": "tableCell",
                      "attrs": {
                        "colspan": 1,
                        "rowspan": 1,
                        "colwidth": null
                      },
                      "content": [
                        {
                          "type": "paragraph",
                          "content": [
                            {
                              "type": "text",
                              "text": "Consistent with the stated definition or worked result."
                            }
                          ]
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "tableRow",
                  "content": [
                    {
                      "type": "tableCell",
                      "attrs": {
                        "colspan": 1,
                        "rowspan": 1,
                        "colwidth": null
                      },
                      "content": [
                        {
                          "type": "paragraph",
                          "content": [
                            {
                              "type": "text",
                              "text": "It has a different filename"
                            }
                          ]
                        }
                      ]
                    },
                    {
                      "type": "tableCell",
                      "attrs": {
                        "colspan": 1,
                        "rowspan": 1,
                        "colwidth": null
                      },
                      "content": [
                        {
                          "type": "paragraph",
                          "content": [
                            {
                              "type": "text",
                              "text": "Does not satisfy the stated question; check the explanation and caution above."
                            }
                          ]
                        }
                      ]
                    }
                  ]
                }
              ]
            },
            {
              "type": "horizontalRule"
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Optional further reading",
                  "marks": [
                    {
                      "type": "link",
                      "attrs": {
                        "href": "https://www.adobe.com/creativecloud/photography/discover.html",
                        "target": "_blank",
                        "rel": "noopener noreferrer"
                      }
                    }
                  ]
                }
              ]
            }
          ]
        },
        "realWorldExample": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Putting the idea to work"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "The important part is the relationship between the given information and the conclusion. Change one stated condition, predict what would change, and explain which part of the reasoning would need to be repeated."
                }
              ]
            }
          ]
        },
        "implementation": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "A clear implementation or application"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "orderedList",
              "content": [
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Describe the specific written, audible, or visible details first."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Connect the detail to the stated musical or historical context."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Support an interpretation with evidence and identify what remains uncertain."
                        }
                      ]
                    }
                  ]
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Check the conclusion: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "It repeats information without adding meaning."
                }
              ]
            }
          ]
        },
        "practiceActivity": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Try it yourself"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "What is a useful reason to remove an otherwise sharp photograph from a series?"
                }
              ]
            },
            {
              "type": "bulletList",
              "content": [
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "It repeats information without adding meaning."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Technical sharpness makes selection unnecessary"
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Every series must contain only one image"
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "It has a different filename"
                        }
                      ]
                    }
                  ]
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Write a short justification for your choice. Refer to the quantities, definition, or evidence in the explanation rather than simply naming an answer."
                }
              ]
            }
          ]
        },
        "practiceSolution": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Solution and justification"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "It repeats information without adding meaning.",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Why the caution matters: ",
                  "marks": [
                    {
                      "type": "italic"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "A strong series is not simply every technically sharp image from a session."
                }
              ]
            }
          ]
        },
        "practiceQuestions": [
          {
            "id": "a845e3bb-3df4-51dc-afc4-0720ee9f7bf2",
            "prompt": "What is a useful reason to remove an otherwise sharp photograph from a series?",
            "options": [
              {
                "id": "7c8c1c8b-3afd-58c8-b864-8d4791baa30a",
                "text": "It repeats information without adding meaning."
              },
              {
                "id": "12a02463-718b-5f09-bdf9-3a0fae6859c7",
                "text": "Technical sharpness makes selection unnecessary"
              },
              {
                "id": "cba833d4-5399-52d5-8e53-d54bd9156c18",
                "text": "Every series must contain only one image"
              },
              {
                "id": "9f777655-5fbe-5e34-8392-db94a30c0f9b",
                "text": "It has a different filename"
              }
            ],
            "correctOptionId": "7c8c1c8b-3afd-58c8-b864-8d4791baa30a"
          },
          {
            "id": "6271fa17-3b3e-57ec-bd5f-cbcf69252d67",
            "prompt": "Is this caution consistent with the explanation? A strong series is not simply every technically sharp image from a session.",
            "options": [
              {
                "id": "04993643-0370-5236-a9bd-a723704d2f33",
                "text": "Yes."
              },
              {
                "id": "b4fbdb32-4fab-5c56-b4ff-8e41d66914ba",
                "text": "No."
              }
            ],
            "correctOptionId": "04993643-0370-5236-a9bd-a723704d2f33"
          },
          {
            "id": "0c78824a-4539-5f70-b8c9-363c68d0f6f1",
            "prompt": "Which statement about this worked example is correct?",
            "options": [
              {
                "id": "b5797a35-d914-5cbd-8441-8bf7b0114ec1",
                "text": "The example proves that its assumptions never matter."
              },
              {
                "id": "f5c327c1-e746-5615-a163-aa30f9495aca",
                "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
              },
              {
                "id": "cf1ebf49-e975-5059-b347-b0f07c1e4405",
                "text": "The result stays valid even when the stated conditions are contradicted."
              }
            ],
            "correctOptionId": "f5c327c1-e746-5615-a163-aa30f9495aca"
          }
        ]
      },
      "created_at": dateDaysAgo(71, 12, 0),
      "created_by": NumberInt(25),
      "modified_at": dateDaysAgo(13, 12, 0),
      "modified_by": NumberInt(25)
    },
{
      "_id": "d0d945e1-b7ee-5bf0-9a57-30773dd103e0",
      "schema_version": NumberInt(1),
      "class_id": NumberInt(25),
      "module_id": "680930eb-c098-5a6b-89ad-627f7a36e631",
      "version": NumberInt(2),
      "draft": {
        "name": "Building a Photo Story: Optional Workshop Draft",
        "learningObjectives": [
          "Explain integrated workshop within building a photo story.",
          "Work through the stated example and justify the result.",
          "Identify and avoid this misconception: A strong series is not simply every technically sharp image from a session."
        ],
        "description": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 2
              },
              "content": [
                {
                  "type": "text",
                  "text": "Integrated workshop"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Build the explanation from its basic terms before trying the example. A useful definition should let you distinguish this idea from a nearby one, not just repeat its name."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Your focus: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "Annotate the worked example specifically for integrated workshop: identify the starting information and each justified conclusion."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Building a Photo Story: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "A photo story uses relationships between images to develop an idea. Establishing views, details, actions, and portraits can provide variety when each contributes something distinct. Sequence creates expectations and connections; repeated images should add meaning rather than fill space. Captions supply verified context, and credits acknowledge sources and collaborators. Review the complete series for gaps, redundancy, consistency, and the dignity of people shown."
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Worked reasoning"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "blockquote",
              "content": [
                {
                  "type": "paragraph",
                  "content": [
                    {
                      "type": "text",
                      "text": "Watch for this mistake: ",
                      "marks": [
                        {
                          "type": "bold"
                        }
                      ]
                    },
                    {
                      "type": "text",
                      "text": "A strong series is not simply every technically sharp image from a session."
                    }
                  ]
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Check your understanding"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "What is a useful reason to remove an otherwise sharp photograph from a series?"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Answer: ",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "It repeats information without adding meaning."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "The answer should follow from the explanation and the given conditions. If you chose another option, locate the definition or relationship that distinguishes it, then work through the example again before moving on."
                }
              ]
            },
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "A reliable approach"
                }
              ]
            },
            {
              "type": "orderedList",
              "content": [
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Describe the specific written, audible, or visible details first."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Connect the detail to the stated musical or historical context."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Support an interpretation with evidence and identify what remains uncertain."
                        }
                      ]
                    }
                  ]
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Keep the distinction clear.",
                  "marks": [
                    {
                      "type": "italic"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": " "
                },
                {
                  "type": "text",
                  "text": "Explain the rule before using a shortcut.",
                  "marks": [
                    {
                      "type": "underline"
                    }
                  ]
                }
              ]
            },
            {
              "type": "horizontalRule"
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Optional further reading",
                  "marks": [
                    {
                      "type": "link",
                      "attrs": {
                        "href": "https://www.adobe.com/creativecloud/photography/discover.html",
                        "target": "_blank",
                        "rel": "noopener noreferrer"
                      }
                    }
                  ]
                }
              ]
            }
          ]
        },
        "practiceActivity": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Try it yourself"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "What is a useful reason to remove an otherwise sharp photograph from a series?"
                }
              ]
            },
            {
              "type": "bulletList",
              "content": [
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Every series must contain only one image"
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "It has a different filename"
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "It repeats information without adding meaning."
                        }
                      ]
                    }
                  ]
                },
                {
                  "type": "listItem",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {
                          "type": "text",
                          "text": "Technical sharpness makes selection unnecessary"
                        }
                      ]
                    }
                  ]
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Write a short justification for your choice. Refer to the quantities, definition, or evidence in the explanation rather than simply naming an answer."
                }
              ]
            }
          ]
        },
        "practiceSolution": {
          "type": "doc",
          "content": [
            {
              "type": "heading",
              "attrs": {
                "level": 3
              },
              "content": [
                {
                  "type": "text",
                  "text": "Solution and justification"
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "It repeats information without adding meaning.",
                  "marks": [
                    {
                      "type": "bold"
                    }
                  ]
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "A series about a repair workshop might begin with its setting, move through hands and tools, and end with a repaired object in use. Each image contributes a different part of the process."
                }
              ]
            },
            {
              "type": "paragraph",
              "content": [
                {
                  "type": "text",
                  "text": "Why the caution matters: ",
                  "marks": [
                    {
                      "type": "italic"
                    }
                  ]
                },
                {
                  "type": "text",
                  "text": "A strong series is not simply every technically sharp image from a session."
                }
              ]
            }
          ]
        },
        "practiceQuestions": [
          {
            "id": "aab92c78-b671-5db0-8cb5-074265dc1715",
            "prompt": "What is a useful reason to remove an otherwise sharp photograph from a series?",
            "options": [
              {
                "id": "d754d6a7-1fe4-5327-accb-0af2555d9f18",
                "text": "Every series must contain only one image"
              },
              {
                "id": "a212f75e-b491-5e0c-9546-fc7f5f5ccebd",
                "text": "It has a different filename"
              },
              {
                "id": "2ed7a38a-6372-5b83-b213-884e434f51ef",
                "text": "It repeats information without adding meaning."
              },
              {
                "id": "b024581e-ae00-551c-afeb-b98f0acf90b7",
                "text": "Technical sharpness makes selection unnecessary"
              }
            ],
            "correctOptionId": "2ed7a38a-6372-5b83-b213-884e434f51ef"
          }
        ]
      },
      "published": null,
      "created_at": dateDaysAgo(71, 12, 0),
      "created_by": NumberInt(25),
      "modified_at": dateDaysAgo(13, 12, 0),
      "modified_by": NumberInt(25)
    }
    ];
    const collection = contentDatabase.getCollection("lessons_mongo");
    for (let index = 0; index < documents.length; index += 100) {
        collection.insertMany(documents.slice(index, index + 100), {ordered: true});
    }
    print("lessons_mongo: part 24, " + documents.length + " documents installed.");
})();
